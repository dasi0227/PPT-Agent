package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolRequest;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool.ToolResponse;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import com.dasi.ppt.agent.domain.agent.service.tool.impl.RenderSlide;
import com.dasi.ppt.agent.domain.agent.service.tool.impl.ViewSlide;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.sse.EventPublisher;
import com.dasi.ppt.agent.domain.shared.enumeration.SessionChangeArea;
import com.dasi.ppt.agent.domain.shared.sse.SseEvent;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage.ToolCall;
import org.springframework.ai.chat.messages.part.MediaPart;
import org.springframework.ai.chat.messages.part.MessagePart;
import org.springframework.ai.chat.messages.part.TextPart;
import org.springframework.ai.content.Media;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.core.GenericTypeResolver;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;

@Component
@RequiredArgsConstructor
public class ToolExecutor {

    private static final String TOOL_DEFINITION_PATH_FORMAT = "tools/%s.json";

    private final Map<String, Tool<?>> tools;
    private final Map<ToolType, ToolDefinition> toolDefinitions = new EnumMap<>(ToolType.class);
    private final Map<ToolType, Schema> toolSchemas = new EnumMap<>(ToolType.class);
    private final IAgentRepository agentRepository;
    private final ObjectMapper objectMapper;
    private final EventPublisher eventPublisher;

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolContext {
        private ToolCall toolCall;
        private String projectId;
        private RunState runState;
        private Set<ToolType> visibleTools;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolResult {
        private boolean success;
        private List<MessagePart> messages;
    }

    // 静态代码块，将所有预先制定好的 tool schema 一次性加载为内存对象来处理
    {
        SchemaRegistryConfig config = SchemaRegistryConfig.builder().errorMessageKeyword("errorMessage").build();
        SchemaRegistry schemaRegistry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12, builder -> builder.schemaRegistryConfig(config));
        for (ToolType toolType : ToolType.values()) {
            ClassPathResource toolResource = new ClassPathResource(TOOL_DEFINITION_PATH_FORMAT.formatted(toolType.getValue()));
            try (InputStream input = toolResource.getInputStream()) {
                JsonNode document = JsonMapper.shared().readTree(input);
                JsonNode inputSchema = document.required("inputSchema");
                ToolDefinition toolDefinition = ToolDefinition.builder()
                        .name(document.required("name").asString())
                        .description(document.required("description").asString())
                        .inputSchema(inputSchema.toString())
                        .build();
                toolDefinitions.put(toolType, toolDefinition);
                toolSchemas.put(toolType, schemaRegistry.getSchema(inputSchema));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        }
    }

    // 拿到所需工具的 Definitions 直接传递给 Agent
    public List<ToolDefinition> getToolDefinitions(Set<ToolType> toolTypes) {
        return toolDefinitions.entrySet()
                .stream()
                .filter(entry -> toolTypes.contains(entry.getKey()))
                .map(Map.Entry::getValue)
                .toList();
    }

    // 根据所需工具拿到 Schema 进行校验
    public Schema getToolSchema(ToolType toolType) {
        return toolSchemas.get(toolType);
    }

    public ToolResult execute(ToolContext toolContext) {
        ToolResponse toolResponse = null;

        ToolCall toolCall = toolContext.getToolCall();
        RunInfo runInfo = toolContext.getRunState().getRunInfo();

        // 1. 缺少 toolCallId 直接返回失败
        if (toolCall.id().isBlank()) {
            toolResponse = buildFailedToolResponse(ToolError.TOOL_CALL_INVALID, "缺少工具调用 ID");
            return buildToolResult(objectMapper.writeValueAsString(toolResponse), null, false);
        }

        // 2. 去重并落库推送 TOOL_CALL
        synchronized (toolContext.getRunState()) {
            if (agentRepository.findToolMessage(runInfo.getId(), toolCall.id(), MessageType.TOOL_CALL) != null) {
                toolResponse = buildFailedToolResponse(ToolError.TOOL_CALL_INVALID, "工具调用已经执行过：" + toolCall.name());
                return buildToolResult(objectMapper.writeValueAsString(toolResponse), null, false);
            }

            String callJson = objectMapper.createObjectNode()
                    .put("name", toolCall.name())
                    .put("arguments", toolCall.arguments())
                    .toString();
            Long callRevision = agentRepository.appendToolMessage(runInfo, toolCall.id(), MessageType.TOOL_CALL, callJson);
            SseEvent.SessionChanged startEvent = SseEvent.SessionChanged.builder()
                    .revision(callRevision.toString())
                    .areas(List.of(SessionChangeArea.RUN, SessionChangeArea.HISTORY, SessionChangeArea.CONTEXT))
                    .build();
            eventPublisher.publish(runInfo.getSessionId(), startEvent);
        }

        // 3.1 工具存在且可用
        ToolType toolType = null;
        try {
            toolType = ToolType.fromValue(toolCall.name());
        } catch (BusinessException ex) {
            toolResponse = buildFailedToolResponse(ToolError.TOOL_CALL_INVALID, "未知工具：" + toolCall.name());
        }
        if (toolResponse == null && !toolContext.getVisibleTools().contains(toolType)) {
            toolResponse = buildFailedToolResponse(ToolError.TOOL_CALL_INVALID, "不可用工具：" + toolCall.name());
        }

        // 3.2 参数格式正确
        JsonNode arguments = null;
        if (toolResponse == null) {
            try {
                arguments = objectMapper.reader()
                        .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                        .readTree(toolCall.arguments());
            } catch (JacksonException ignored) {
                toolResponse = buildFailedToolResponse(ToolError.TOOL_ARGUMENT_INVALID, "工具参数解析为 JSON 对象失败：" + toolCall.name());
            }
        }

        // 3.3 参数内容正确
        if (toolResponse == null) {
            List<Error> errors = toolSchemas.get(toolType).validate(arguments);
            if (!errors.isEmpty()) {
                toolResponse = buildFailedToolResponse(ToolError.TOOL_ARGUMENT_INVALID, errors.get(0).toString());
            }
        }

        // 4. 校验全部通过，在锁外执行工具（避免阻塞等待审批期间占用 RunState 锁）
        if (toolResponse == null) {
            try {
                // 4.1 解析为请求对象
                Tool<ToolRequest> tool = (Tool<ToolRequest>) tools.get(toolCall.name());
                Class<?> requestType = GenericTypeResolver.resolveTypeArgument(tool.getClass(), Tool.class);
                ToolRequest toolRequest = (ToolRequest) objectMapper.treeToValue(arguments, requestType);
                // 4.2 设置本次工具调用的上下文
                toolRequest.setToolContext(toolContext);
                // 4.3 执行工具
                toolResponse = tool.execute(toolRequest);
            } catch (CancellationException ex) {
                throw ex;
            } catch (Exception ex) {
                toolResponse = buildFailedToolResponse(ToolError.TOOL_EXECUTE_FAIL, ex.getMessage());
            }
        }

        // 5. 结束后的落库和推送
        String resultJson = objectMapper.writeValueAsString(toolResponse);
        synchronized (toolContext.getRunState()) {
            Long resultRevision = agentRepository.appendToolMessage(runInfo, toolCall.id(), MessageType.TOOL_RESULT, resultJson);
            SseEvent.SessionChanged finishEvent = SseEvent.SessionChanged.builder()
                    .revision(resultRevision.toString())
                    .areas(List.of(SessionChangeArea.RUN, SessionChangeArea.HISTORY, SessionChangeArea.CONTEXT))
                    .build();
            eventPublisher.publish(runInfo.getSessionId(), finishEvent);
        }

        // 6. 根据工具类型取出需要随文本一并返回的图片
        boolean success = toolResponse.getToolStatus() == ToolStatus.COMPLETED;
        byte[] image = null;
        if (toolResponse instanceof ViewSlide.Response viewSlideResponse) {
            image = viewSlideResponse.getImage();
        } else if (toolResponse instanceof RenderSlide.Response renderSlideResponse) {
            image = renderSlideResponse.getScreenshot();
        }
        return buildToolResult(resultJson, image, success);
    }

    private ToolResult buildToolResult(String text, byte[] image, boolean success) {
        List<MessagePart> messageParts = new ArrayList<>();
        if (text != null) {
            messageParts.add(TextPart.of(text));
        }
        if (image != null) {
            Media media = Media.builder()
                    .mimeType(MimeTypeUtils.IMAGE_PNG)
                    .data(image)
                    .build();
            messageParts.add(MediaPart.of(media));
        }
        return ToolResult.builder()
                .success(success)
                .messages(List.copyOf(messageParts))
                .build();
    }

    private ToolResponse buildFailedToolResponse(ToolError toolError, String reason) {
        return ToolResponse.builder()
                .toolStatus(ToolStatus.FAILED)
                .toolError(toolError)
                .reason(reason)
                .build();
    }

}
