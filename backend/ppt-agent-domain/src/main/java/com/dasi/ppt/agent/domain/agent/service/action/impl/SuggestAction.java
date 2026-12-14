package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.action.ActionModel;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.SuggestPrompt;
import com.dasi.ppt.agent.domain.project.service.DeckService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("suggest")
@RequiredArgsConstructor
public class SuggestAction implements Action<SuggestAction.Request> {

    private final DeckService deckService;
    private final SuggestPrompt suggestPrompt;
    private final ActionModel actionModel;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends ActionRequest {
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends ActionResponse {
        private List<String> requests;
    }

    @Override
    public Response execute(Request request) {
        // 1. 结合当前文稿与受理时的计划和会话历史
        ActionContext context = request.getActionContext();
        SuggestPrompt.Input input = SuggestPrompt.Input.builder()
                .projectContext(deckService.readDeck(context.getProjectId()))
                .currentPlan(context.getCurrentPlan())
                .history(context.getHistory())
                .build();

        // 2. 保留建议的展示顺序，没有合适的下一步时允许返回空列表
        return actionModel.call(context, suggestPrompt.assemble(input), suggestPrompt.getToolDefinitions(), arguments ->
                Response.builder()
                        .requests(ActionModel.lines(arguments, "requests"))
                        .build());
    }
}
