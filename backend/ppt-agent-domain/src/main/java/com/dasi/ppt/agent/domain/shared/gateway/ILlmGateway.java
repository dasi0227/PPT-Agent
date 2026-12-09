package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.agent.service.tool.ToolExecutor;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.exception.LlmCallException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.tool.definition.ToolDefinition;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.function.BooleanSupplier;

public interface ILlmGateway {

    LlmResponse call(LlmRequest llmRequest, ModelConfigSettings primaryModelConfig, ModelConfigSettings fallbackModelConfig, BooleanSupplier cancellationRequested) throws LlmCallException;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class LlmRequest {
        private List<Message> messages;
        private List<ToolDefinition> toolDefinitions;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class LlmResponse {
        private String modelConfigId;
        private String text;
        private String reasoning;
        private List<ToolExecutor.ToolCall> toolCalls;
        private List<Usage> usages;
        private JsonNode raw;

        @Builder
        @Getter
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Usage {
            private Long inputTokens;
            private Long outputTokens;
            private Long totalTokens;
        }
    }
}
