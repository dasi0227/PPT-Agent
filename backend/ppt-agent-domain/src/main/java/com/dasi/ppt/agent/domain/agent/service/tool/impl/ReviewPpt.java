package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionDecision;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.ReviewPrompt;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunConfig;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import com.dasi.ppt.agent.domain.project.model.entity.DeckChange;
import com.dasi.ppt.agent.domain.project.service.ThumbnailService;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.Deck.Slide;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component("review_ppt")
@RequiredArgsConstructor
public class ReviewPpt implements Tool<ReviewPpt.Request> {

    private final IAgentRepository agentRepository;
    private final DeckService deckService;
    private final ThumbnailService thumbnailService;
    private final IRenderGateway renderGateway;
    private final ReviewPrompt reviewPrompt;
    private final ILlmGateway llmGateway;
    private final ObjectMapper objectMapper;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String demand;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private String result;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文并校验审查要求非空白
        String projectId = request.getToolContext().getProjectId();
        RunState runState = request.getToolContext().getRunState();
        RunInfo runInfo = runState.getRunInfo();
        RunConfig runConfig = runState.getRunConfig();
        String demand = request.getDemand();
        if (demand.isBlank()) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason("审查要求 demand 不能为空白。")
                    .correction("请提供包含审查范围、用户要求、约束与验收标准的自包含审查说明后重试。")
                    .build();
        }

        // 2. 查询当前 Run 消息，按时间顺序收集已接受的用户指令与历史已完成审查记录
        List<SessionMessage> runMessages = agentRepository.listRunMessages(runInfo.getId());
        List<String> userInstructions = new ArrayList<>();
        Map<String, String> reviewDemands = new HashMap<>();
        List<ReviewPrompt.ReviewRecord> reviewHistory = new ArrayList<>();
        for (SessionMessage message : runMessages) {
            MessageType messageType = message.getMessageType();
            JsonNode content = message.getContent();

            // 2.1 收集本 Run 的原始指令和已接受的追加指令（含 DOM 选区注释）
            if (messageType == MessageType.INSTRUCTION) {
                InstructionDecision decision = message.getInstructionDecision();
                boolean accepted = message.getInstructionStatus() == InstructionStatus.SENT
                        && (decision == null || decision == InstructionDecision.TASK || decision == InstructionDecision.GOSSIP);
                if (!accepted) {
                    continue;
                }
                List<String> parts = new ArrayList<>();
                String text = content.path("text").asString("");
                if (!text.isBlank()) {
                    parts.add(text);
                }
                for (JsonNode reference : content.path("references")) {
                    String comment = reference.path("comment").asString("");
                    if (!comment.isBlank()) {
                        String refSlideId = reference.path("slide_id").asString("");
                        parts.add(refSlideId.isBlank() ? comment : "[" + refSlideId + "] " + comment);
                    }
                }
                if (!parts.isEmpty()) {
                    userInstructions.add(String.join("\n", parts));
                }
                continue;
            }

            // 2.2 记录历史 review_ppt 调用的审查要求
            if (messageType == MessageType.TOOL_CALL && ToolType.REVIEW_PPT.getValue().equals(content.path("name").asString(""))) {
                try {
                    String historicalDemand = objectMapper.readTree(content.path("arguments").asString("")).path("demand").asString("");
                    reviewDemands.put(message.getToolCallId(), historicalDemand);
                } catch (JacksonException ignored) {
                    // 参数解析失败的调用不会有 completed 结果，直接跳过
                }
                continue;
            }

            // 2.3 关联历史已完成的 review_ppt 结果
            if (messageType == MessageType.TOOL_RESULT
                    && reviewDemands.containsKey(message.getToolCallId())
                    && ToolStatus.COMPLETED.getValue().equals(content.path("tool_status").asString(""))) {
                reviewHistory.add(ReviewPrompt.ReviewRecord.builder()
                        .request(reviewDemands.get(message.getToolCallId()))
                        .response(content.path("result").asString(""))
                        .build());
            }
        }

        // 3. 读取当前文稿，为已有 HTML 的页面准备渲染请求
        Deck deck = deckService.readDeck(projectId);
        Map<String, IRenderGateway.RenderRequest> renderRequests = new LinkedHashMap<>();
        for (Slide slide : deck.getSlides()) {
            if (slide.getHtml().getContent() == null) {
                continue;
            }
            IRenderGateway.RenderRequest renderRequest = thumbnailService.getRenderRequest(projectId, slide.getSlideId());
            if (renderRequest != null) {
                renderRequests.put(slide.getSlideId(), renderRequest);
            }
        }

        // 4. 按大纲顺序渲染各页原生 PNG 截图
        Map<String, byte[]> screenshots = new LinkedHashMap<>(renderRequests.size());
        for (Map.Entry<String, IRenderGateway.RenderRequest> entry : renderRequests.entrySet()) {
            String slideId = entry.getKey();
            try {
                screenshots.put(slideId, renderGateway.render(entry.getValue()).getScreenshot());
            } catch (GatewayException | BusinessException ex) {
                if (ex instanceof BusinessException business && business.getErrorCode() != ErrorCode.INVALID_ARGUMENT
                        || ex instanceof GatewayException gateway && gateway.getErrorCode() != ErrorCode.RENDER_UNAVAILABLE) {
                    throw ex;
                }
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.RENDER_FAILED)
                        .reason("渲染审查页面失败（" + slideId + "）：" + ex.getMessage())
                        .correction("请检查该页面 HTML 后重试；若为渲染服务暂时不可用，请稍后重试。")
                        .build();
            }
        }

        // 5. 结合本 Run 已提交的净差异，通过 ReviewPrompt 独立拼装审查消息
        List<DeckChange> changes = List.copyOf(runState.getFileChanges().values());
        ReviewPrompt.Input reviewInput = ReviewPrompt.Input.builder()
                .userInstructions(List.copyOf(userInstructions))
                .demand(demand)
                .reviewHistory(List.copyOf(reviewHistory))
                .deck(deck)
                .screenshots(screenshots)
                .changes(changes)
                .build();

        // 6. 使用本 Run 固定的主模型与主路备用配置调用 LLM（不计入主循环用量）
        List<ModelConfigSettings> modelConfigs = runConfig.getMainFallback() == null
                ? List.of(runConfig.getSelectedModel())
                : List.of(runConfig.getSelectedModel(), runConfig.getMainFallback());
        ILlmGateway.LlmRequest llmRequest = ILlmGateway.LlmRequest.builder()
                .messages(reviewPrompt.assemble(reviewInput))
                .toolDefinitions(List.of())
                .modelConfigs(modelConfigs)
                .build();
        ILlmGateway.LlmResponse llmResponse;
        try {
            llmResponse = llmGateway.call(llmRequest);
        } catch (GatewayException ex) {
            if (ex.getErrorCode() != ErrorCode.LLM_CALL_FAILED) {
                throw ex;
            }
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("调用审查模型失败：" + ex.getMessage())
                    .correction("审查模型调用失败，可稍后重试 review_ppt。")
                    .build();
        }
        String reviewResult = llmResponse.getAssistantMessage().getText();
        if (reviewResult == null || reviewResult.isBlank()) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("审查模型未返回有效审查内容。")
                    .correction("请稍后重试 review_ppt。")
                    .build();
        }

        // 7. 返回完整审查文本
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .result(reviewResult)
                .build();
    }
}
