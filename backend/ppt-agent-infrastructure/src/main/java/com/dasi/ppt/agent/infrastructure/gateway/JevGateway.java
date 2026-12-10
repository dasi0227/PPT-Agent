package com.dasi.ppt.agent.infrastructure.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.agent.model.enumeration.QuestionType;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.IJevGateway;
import com.dasi.ppt.agent.infrastructure.properties.JevProperties;
import io.github.premocloud.typesafe.ChoiceAnswer;
import io.github.premocloud.typesafe.NoulAnswer;
import io.github.premocloud.typesafe.ScoreAnswer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class JevGateway implements IJevGateway {

    private static final int MAX_ATTEMPTS = 2;
    private static final Duration RETRY_DELAY = Duration.ofMillis(250);
    private static final int MAX_REQUEST_BYTES = 32 * 1024 * 1024;
    private static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024;

    private final JevProperties jevProperties;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Override
    public JevResponse evaluate(JevRequest jevRequest, CancellationSignal cancellation) {

        // 1. 构造请求载荷
        cancellation.throwIfCancelled();
        String text = jevRequest.getText();
        byte[] image = jevRequest.getImage();

        // 1.1 构造共用的 JSON 字段
        ObjectNode payload = objectMapper.createObjectNode();
        payload.put("model", jevProperties.getModel());
        ObjectNode questions = payload.putObject("questions");
        RequestBody requestBody;
        try {
            jevRequest.getQuestions().forEach((id, question) -> questions.set(id, objectMapper.valueToTree(question)));
            MediaType json = MediaType.get("application/json");

            // 1.2 纯文本分支，只需要写 text
            if (image == null) {
                payload.put("state", text);
                requestBody = RequestBody.create(objectMapper.writeValueAsBytes(payload), json);
            } else {

                // 1.3 将 1920×1080 的渲染截图等比缩至 1568×882
                BufferedImage source = ImageIO.read(new ByteArrayInputStream(image));
                BufferedImage resized = new BufferedImage(1568, 882, BufferedImage.TYPE_INT_ARGB);
                Graphics2D graphics = resized.createGraphics();
                try {
                    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    graphics.drawImage(source, 0, 0, resized.getWidth(), resized.getHeight(), null);
                } finally {
                    graphics.dispose();
                }
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                ImageIO.write(resized, "png", png);

                // 1.4 用同一个 imageId 关联 state 中的图片引用和表单中的 PNG 文件
                String imageId = UUID.randomUUID().toString();
                payload.putArray("state").add(text).add(imageId);
                payload.putObject("assets").putObject(imageId).put("type", "image").put("part", imageId);
                requestBody = new MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("request", null, RequestBody.create(objectMapper.writeValueAsBytes(payload), json))
                        .addFormDataPart(imageId, imageId, RequestBody.create(png.toByteArray(), MediaType.get("image/png")))
                        .build();
            }

            // 1.5 检查请求体是否超限
            if (requestBody.contentLength() > MAX_REQUEST_BYTES) {
                throw new GatewayException(ErrorCode.JEV_CALL_FAILED, "JEV 请求体超过大小上限");
            }
        } catch (IOException | JacksonException ex) {
            throw new GatewayException(ErrorCode.JEV_CALL_FAILED, "构建 JEV 请求失败", ex);
        }

        // 2. 构造并发送请求
        cancellation.throwIfCancelled();
        Request httpRequest = new Request.Builder()
                .url(jevProperties.getBaseUrl())
                .header("Authorization", "Bearer " + jevProperties.getKey())
                .header("TypeSafe-Danger-Zone-Images", "true")
                .post(requestBody)
                .build();
        byte[] responseBody;
        for (int attempt = 1; ; attempt++) {
            cancellation.throwIfCancelled();
            try (Response response = httpClient.newCall(httpRequest).execute()) {
                if (response.isSuccessful()) {
                    responseBody = response.body().byteStream().readNBytes(MAX_RESPONSE_BYTES + 1);
                    if (responseBody.length > MAX_RESPONSE_BYTES) {
                        cancellation.throwIfCancelled();
                        throw new GatewayException(ErrorCode.JEV_CALL_FAILED, "JEV 响应体超过大小上限");
                    }
                    break;
                }
                cancellation.throwIfCancelled();
                if (attempt == MAX_ATTEMPTS) {
                    throw new GatewayException(ErrorCode.JEV_CALL_FAILED, "JEV 请求失败：" + response.code());
                }
            } catch (IOException ex) {
                cancellation.throwIfCancelled();
                if (attempt == MAX_ATTEMPTS) {
                    throw new GatewayException(ErrorCode.JEV_CALL_FAILED, "JEV 请求失败", ex);
                }
            }
            try {
                Thread.sleep(RETRY_DELAY.toMillis());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                cancellation.throwIfCancelled();
            }
        }

        // 3. 校验答案集合和题号
        cancellation.throwIfCancelled();
        JsonNode answers;
        try {
            answers = objectMapper.readTree(responseBody).path("answers");
        } catch (JacksonException ex) {
            throw new GatewayException(ErrorCode.JEV_CALL_FAILED, "解析 JEV 响应失败", ex);
        }
        if (!answers.isObject() || answers.isEmpty() || !jevRequest.getQuestions().keySet().containsAll(answers.propertyNames())) {
            throw new GatewayException(ErrorCode.JEV_CALL_FAILED, "JEV 响应缺少有效答案集合或包含未知题号");
        }

        // 4. 按照题型收集答案
        Map<String, NoulAnswer> nouls = new HashMap<>();
        Map<String, ChoiceAnswer<String>> choices = new HashMap<>();
        Map<String, ScoreAnswer> scores = new HashMap<>();
        for (Map.Entry<String, JsonNode> entry : answers.properties()) {
            String id = entry.getKey();
            JsonNode value = entry.getValue();
            try {
                QuestionType type = QuestionType.fromValue(value.path("type").asString(""));
                if (!type.getValue().equals(questions.get(id).path("type").asString(""))) {
                    log.warn("JEV 答案与请求题型不符，已忽略，questionId={}", id);
                    continue;
                }
                switch (type) {
                    case NOUL -> {
                        nouls.put(id, objectMapper.treeToValue(value, NoulAnswer.class));
                    }
                    case CHOICE -> {
                        ChoiceAnswer<String> answer = objectMapper.treeToValue(value, new TypeReference<>() {});
                        choices.put(id, answer);
                    }
                    case SCORE -> {
                        ScoreAnswer answer = objectMapper.treeToValue(value, ScoreAnswer.class);
                        scores.put(id, answer);
                    }
                }
            } catch (BusinessException | JacksonException ex) {
                log.warn("JEV 单题答案格式无效，已忽略，questionId={}", id);
            }
        }

        // 5. 返回响应
        cancellation.throwIfCancelled();
        return JevResponse.builder()
                .nouls(Map.copyOf(nouls))
                .choices(Map.copyOf(choices))
                .scores(Map.copyOf(scores))
                .build();
    }

}
