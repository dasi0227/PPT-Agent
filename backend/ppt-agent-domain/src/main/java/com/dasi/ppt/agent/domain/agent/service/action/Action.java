package com.dasi.ppt.agent.domain.agent.service.action;

import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionRequest;
import com.dasi.ppt.agent.domain.agent.service.action.Action.ActionResponse;
import com.dasi.ppt.agent.domain.agent.service.action.ActionExecutor.ActionContext;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.ai.chat.messages.AssistantMessage;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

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
    @NoArgsConstructor
    class ActionResponse {
    }

    @Data
    @SuperBuilder
    @NoArgsConstructor
    class ActionOutput {

        /** 校验并读取操作的模型输出。 */
        public static <T extends ActionOutput> T readOutput(ObjectMapper objectMapper, AssistantMessage assistantMessage, Schema outputSchema, Class<T> outputType) {
            // 1. 只接受一份完整的 JSON 正文
            if (assistantMessage.hasToolCalls() || !assistantMessage.getMedia().isEmpty()) {
                throw invalid("操作结果只允许返回 JSON 正文。");
            }
            JsonNode outputNode;
            try {
                outputNode = objectMapper.readTree(assistantMessage.getText());
            } catch (JacksonException ex) {
                throw invalid("操作结果必须是单个完整的 JSON 对象，不能包含额外文本。");
            }

            // 2. 按操作的输出 Schema 校验后读取模型产物
            List<Error> errors = outputSchema.validate(outputNode);
            if (!errors.isEmpty()) {
                throw invalid(errors.get(0).toString());
            }
            return objectMapper.treeToValue(outputNode, outputType);
        }
    }
}
