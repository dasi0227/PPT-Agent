package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.ReferenceType;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.ReviewPrompt;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunConfig;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.project.service.AttachmentService;
import com.dasi.ppt.agent.domain.project.service.RenderService;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.RenderRequest;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component("review_deck")
@RequiredArgsConstructor
public class ReviewDeck implements Tool<ReviewDeck.Request> {

    private final IAgentRepository agentRepository;
    private final AttachmentService attachmentService;
    private final DeckService deckService;
    private final RenderService renderService;
    private final IRenderGateway renderGateway;
    private final ReviewPrompt reviewPrompt;
    private final ILlmGateway llmGateway;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String reviewInstruction;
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
        String reviewInstruction = request.getReviewInstruction();
        if (reviewInstruction.isBlank()) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                    .reason("审查要求 review_instruction 不能为空白。")
                    .correction("请提供包含审查范围、用户要求、约束与验收标准的自包含审查说明后重试。")
                    .build();
        }

        // 2. 查询本 Run 的完整历史，仅为参与审查的指令加载图片
        List<SessionMessage> history = agentRepository.listRunMessages(runInfo.getId());
        for (SessionMessage sessionMessage : history) {
            if (!ReviewPrompt.includesUserInstruction(sessionMessage)) {
                continue;
            }
            Map<String, byte[]> images = new HashMap<>();
            for (JsonNode reference : sessionMessage.getContent().path("references")) {
                if (ReferenceType.IMAGE.getValue().equals(reference.path("type").asString())) {
                    String attachmentId = reference.required("attachment_id").asString();
                    images.computeIfAbsent(attachmentId, id -> attachmentService.readAttachment(projectId, id));
                }
            }
            sessionMessage.setImages(images);
        }

        // 3. 截图与审查提示词复用同一份文稿
        Deck deck = deckService.readDeck(projectId);
        List<RenderRequest> renderRequests = renderService.getRenderRequests(projectId, deck);

        // 4. 按大纲顺序渲染各页原生 PNG 截图
        Map<String, byte[]> screenshots = new LinkedHashMap<>(renderRequests.size());
        for (RenderRequest renderRequest : renderRequests) {
            String slideId = renderRequest.getSlideId();
            try {
                screenshots.put(slideId, renderGateway.render(renderRequest).getScreenshot());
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
        ReviewPrompt.Input reviewInput = ReviewPrompt.Input.builder()
                .deck(deck)
                .demand(reviewInstruction)
                .history(history)
                .fileChanges(runState.getFileChanges())
                .screenshots(screenshots)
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
                    .correction("审查模型调用失败，可稍后重试 review_deck。")
                    .build();
        }
        String reviewResult = llmResponse.getAssistantMessage().getText();
        if (reviewResult == null || reviewResult.isBlank()) {
            return Response.builder()
                    .toolStatus(ToolStatus.FAILED)
                    .toolError(ToolError.TOOL_EXECUTE_FAIL)
                    .reason("审查模型未返回有效审查内容。")
                    .correction("请稍后重试 review_deck。")
                    .build();
        }

        // 7. 返回完整审查文本
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .result(reviewResult)
                .build();
    }
}
