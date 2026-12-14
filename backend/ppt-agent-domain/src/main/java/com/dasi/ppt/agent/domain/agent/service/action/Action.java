package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

public interface Action<R extends ActionRequest> {

    /** 执行操作并返回结果。 */
    ActionResponse execute(R request);

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ActionRequest {
        @Setter
        @JsonIgnore
        private ActionContext actionContext;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    class ActionResponse {
    }
}
