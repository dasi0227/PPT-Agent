package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

public interface Action<R extends ActionRequest> {

    ActionResponse execute(R request);

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ActionRequest {
        @Setter
        private ActionContext actionContext;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    class ActionResponse {
    }
}
