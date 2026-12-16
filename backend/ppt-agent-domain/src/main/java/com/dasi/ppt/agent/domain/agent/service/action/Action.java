package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionResponse;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.networknt.schema.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

public interface Action<I extends ActionRequest, O extends ActionResponse> {

    /** 执行旁路操作并返回业务产物。 */
    O execute(I request);

    /** 复核并尝试应用业务产物。 */
    boolean tryApply(ActionContext actionContext, O response);

    @Data
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ActionRequest {
        private ActionContext actionContext;
        private Schema outputSchema;
    }

    @Data
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ActionResponse {
    }

    @Data
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    class ActionOutput {
    }
}
