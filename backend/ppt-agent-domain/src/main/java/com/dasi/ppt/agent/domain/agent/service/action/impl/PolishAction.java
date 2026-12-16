package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("polish")
public class PolishAction implements Action<PolishAction.Request, PolishAction.Response> {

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

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        throw new UnsupportedOperationException();
    }
}
