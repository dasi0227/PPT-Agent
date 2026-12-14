package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.dasi.ppt.agent.domain.agent.service.action.ActionModel;
import com.dasi.ppt.agent.domain.agent.service.prompt.impl.RenamePrompt;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("rename")
@RequiredArgsConstructor
public class RenameAction implements Action<RenameAction.Request> {

    private final RenamePrompt renamePrompt;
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
        private String title;
        @JsonIgnore
        private boolean keep;
    }

    @Override
    public Response execute(Request request) {
        // 1. 使用受理时的标题和对话材料
        ActionContext context = request.getActionContext();
        RenamePrompt.Input input = RenamePrompt.Input.builder()
                .currentTitle(context.getOriginalTitle())
                .history(context.getHistory())
                .build();

        // 2. 一次决策得到保留或改名后的标题，写回时由执行器复核原名
        return actionModel.call(context, renamePrompt.assemble(input), renamePrompt.getToolDefinitions(), arguments -> {
            boolean keep = "keep".equals(arguments.get("action").asString());
            return Response.builder()
                    .keep(keep)
                    .title(keep ? context.getOriginalTitle() : ActionModel.title(arguments))
                    .build();
        });
    }
}
