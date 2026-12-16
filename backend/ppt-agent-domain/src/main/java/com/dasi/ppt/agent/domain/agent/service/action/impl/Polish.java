package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.PolishPrompt;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("polish")
@RequiredArgsConstructor
public class Polish implements Action<Polish.Request, Polish.Response> {

    private final PolishPrompt polishPrompt;
    private final ILlmGateway llmGateway;
    private final ObjectMapper objectMapper;
    private final ThreadService threadService;

    private static final Pattern INLINE_REFERENCE = Pattern.compile(
            "\\\\[\\\\「]|「(?:skill|component|slide):[A-Za-z0-9_-]+」");

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends ActionRequest {
        private String text;
        private String baseActionId;
        private String feedback;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends ActionResponse {
        private String title;
        private String content;
        private boolean changed;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Output extends ActionOutput {
        private String title;
        private String content;
    }

    @Override
    public Response execute(Request request) {
        // 1. 首次使用请求原文，修订时沿用首次原稿并附上最近成功的草稿和反馈
        ActionContext actionContext = request.getActionContext();
        String originalDraft = request.getBaseActionId() == null ? request.getText() : actionContext.getOriginalDraft();
        PolishPrompt.Input polishInput = PolishPrompt.Input.builder()
                .originalDraft(originalDraft)
                .previousDraft(actionContext.getPreviousDraft())
                .revisionInstruction(request.getFeedback())
                .build();
        ILlmGateway.LlmRequest llmRequest = ILlmGateway.LlmRequest.builder()
                .messages(polishPrompt.assemble(polishInput))
                .toolDefinitions(List.of())
                .modelConfigs(actionContext.getModelConfigs())
                .build();
        AssistantMessage assistantMessage = llmGateway.call(llmRequest).getAssistantMessage();
        Output output = ActionOutput.readOutput(objectMapper, assistantMessage, request.getOutputSchema(), Output.class);

        // 2. 对照原稿核对行内引用和转义序列，保留正文首尾空白
        String content = output.getContent();
        if (!countInlineReferences(originalDraft).equals(countInlineReferences(content))) {
            throw invalid("润色稿必须保留原稿中的行内引用、转义字符及其出现次数。");
        }
        return Response.builder()
                .title(output.getTitle().strip())
                .content(content)
                .changed(!originalDraft.equals(content))
                .build();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        threadService.checkCancelled();
        return true;
    }

    private Map<String, Long> countInlineReferences(String text) {
        return INLINE_REFERENCE.matcher(text).results()
                .collect(Collectors.groupingBy(MatchResult::group, Collectors.counting()));
    }
}
