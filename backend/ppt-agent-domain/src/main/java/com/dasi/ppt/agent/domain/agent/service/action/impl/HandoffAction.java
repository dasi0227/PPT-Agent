package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.action.ActionModel;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.HandoffPrompt;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.Arrays;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Component("handoff")
@RequiredArgsConstructor
public class HandoffAction implements Action<HandoffAction.Request> {

    private final DeckService deckService;
    private final HandoffPrompt handoffPrompt;
    private final ActionModel actionModel;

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

    @Override
    public Response execute(Request request) {
        // 1. 校验修订基准，结合当前文稿和会话材料生成完整交接稿
        ActionContext context = request.getActionContext();
        String lastRevision = context.revisionContent(request.getBaseActionId(), request.getFeedback());
        HandoffPrompt.Input input = HandoffPrompt.Input.builder()
                .projectContext(deckService.readDeck(context.getProjectId()))
                .history(context.getHistory())
                .lastRevision(lastRevision)
                .revisionFeedback(request.getFeedback())
                .build();

        // 2. 校验约定的五段结构，标题允许使用用户的语言
        return actionModel.call(context, handoffPrompt.assemble(input), handoffPrompt.getToolDefinitions(), arguments -> {
            String content = ActionModel.content(arguments);
            String[] sections = content.split("(?m)^##[ \\t]+\\S.*$", -1);
            if (sections.length != 6 || Arrays.stream(sections, 1, sections.length).anyMatch(String::isBlank)) {
                throw invalid("交接稿须按顺序使用五个二级标题，分别包含参考文件、需求介绍与解释、执行说明、目标要求和输出要求。");
            }
            return Response.builder()
                    .title(ActionModel.title(arguments))
                    .content(content)
                    .build();
        });
    }
}
