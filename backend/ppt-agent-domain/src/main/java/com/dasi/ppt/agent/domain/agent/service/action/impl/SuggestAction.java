package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("suggest")
public class SuggestAction implements Action<SuggestAction.Request, SuggestAction.Response> {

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
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        throw new UnsupportedOperationException();
    }
}
