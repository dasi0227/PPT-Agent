package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.repository.IAgentRepository;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.ReviewPrompt;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunConfig;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunInfo;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.entity.Appearance;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.AppException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway;
import com.dasi.ppt.agent.domain.shared.gateway.IRenderGateway.RenderRequest;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.LockService;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component("review_deck")
@RequiredArgsConstructor
public class ReviewDeck implements Tool<ReviewDeck.Request> {

    private final IAgentRepository agentRepository;
    private final LockService lockService;
    private final TransactionTemplate transactionTemplate;
    private final DeckService deckService;
    private final ImageService imageService;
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

    @Getter
    @Builder
    private static class DeckSnapshot {
        private Deck deck;
        private Appearance appearance;
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文并校验审查要求非空白
        RunState runState = request.getToolContext().getRunState();
        RunInfo runInfo = runState.getRunInfo();
        String projectId = runInfo.getProjectId();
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

        // 2. 查询本 Run 的完整历史
        List<SessionMessage> history = agentRepository.listRunMessages(runInfo.getId());

        // 3. 截图与审查提示词复用同一份文稿，仅在有页面需要渲染时查询一次外观
        DeckSnapshot deckSnapshot = lockService.withProjectLock(projectId, () -> {
            Deck deck = deckService.readDeck(projectId);
            Appearance appearance = null;
            if (deck.getSlides().stream().anyMatch(slide -> slide.getHtml().getValue() != null)) {
                appearance = transactionTemplate.execute(transactionStatus -> agentRepository.findRenderAppearance(projectId));
            }
            return DeckSnapshot.builder().deck(deck).appearance(appearance).build();
        });
        List<RenderRequest> renderRequests = imageService.getRenderRequests(deckSnapshot.getDeck(), deckSnapshot.getAppearance());

        // 4. 按大纲顺序渲染各页原生 PNG 截图
        Map<String, byte[]> screenshots = new LinkedHashMap<>(renderRequests.size());
        for (RenderRequest renderRequest : renderRequests) {
            String slideId = renderRequest.getSlideId();
            try {
                screenshots.put(slideId, renderGateway.render(renderRequest).getScreenshot());
            } catch (AppException ex) {
                if (!ToolError.isRenderFailure(ex)) {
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
                .projectId(projectId)
                .deck(deckSnapshot.getDeck())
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
