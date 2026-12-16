package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("rename")
public class RenameAction implements Action<RenameAction.Request, RenameAction.Response> {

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
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean tryApply(ActionContext actionContext, Response response) {
        throw new UnsupportedOperationException();
    }
}
