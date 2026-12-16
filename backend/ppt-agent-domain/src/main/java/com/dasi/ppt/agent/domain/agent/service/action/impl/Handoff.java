package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.HandoffPrompt;
import com.dasi.ppt.agent.domain.shared.gateway.ILlmGateway;
import com.dasi.ppt.agent.domain.shared.service.DeckService;
import com.dasi.ppt.agent.domain.shared.service.ThreadService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("handoff")
@RequiredArgsConstructor
public class Handoff implements Action<Handoff.Request, Handoff.Response> {

    private final DeckService deckService;
    private final HandoffPrompt handoffPrompt;
    private final ILlmGateway llmGateway;
    private final ObjectMapper objectMapper;
    private final ThreadService threadService;

    private static final List<List<String>> SECTION_TITLES = List.of(
            List.of("参考文件", "需求介绍与解释", "执行说明", "目标要求", "输出要求"),
            List.of("Reference Files", "Requirements and Rationale", "Execution Instructions", "Target Outcomes", "Output Requirements"));

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends ActionRequest {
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
        // 1. 结合当前文稿和会话历史生成完整交接稿，修订时附上上一版及反馈
        ActionContext actionContext = request.getActionContext();
        HandoffPrompt.Input handoffInput = HandoffPrompt.Input.builder()
                .deck(deckService.readDeck(actionContext.getActionRecord().getProjectId()))
                .history(actionContext.getHistory())
                .previousDraft(actionContext.getPreviousDraft())
                .revisionInstruction(request.getFeedback())
                .build();
        ILlmGateway.LlmRequest llmRequest = ILlmGateway.LlmRequest.builder()
                .messages(handoffPrompt.assemble(handoffInput))
                .toolDefinitions(List.of())
                .modelConfigs(actionContext.getModelConfigs())
                .build();
        AssistantMessage assistantMessage = llmGateway.call(llmRequest).getAssistantMessage();
        Output output = ActionOutput.readOutput(objectMapper, assistantMessage, request.getOutputSchema(), Output.class);

        // 2. 核对五个二级标题及各节正文
        String[] sections = output.getContent().split("(?m)^##[ \t]+", -1);
        if (sections.length != 6) {
            throw invalid("交接稿必须包含五个二级标题。");
        }
        List<String> titles = new ArrayList<>();
        for (int i = 1; i < sections.length; i++) {
            String[] section = sections[i].split("\\R", 2);
            if (section.length != 2 || section[0].isBlank() || section[1].isBlank()) {
                throw invalid("交接稿每节都必须包含标题和正文。");
            }
            titles.add(section[0].strip());
        }

        // 3. 中英文沿用提示词规定的标题顺序，其他语言允许翻译标题
        for (List<String> expected : SECTION_TITLES) {
            if (!Collections.disjoint(titles, expected) && !titles.equals(expected)) {
                throw invalid("交接稿须依次说明参考文件、需求介绍与解释、执行说明、目标要求和输出要求。");
            }
        }
        return Response.builder()
                .title(output.getTitle().strip())
                .content(output.getContent())
                .build();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        threadService.checkCancelled();
        return true;
    }
}
