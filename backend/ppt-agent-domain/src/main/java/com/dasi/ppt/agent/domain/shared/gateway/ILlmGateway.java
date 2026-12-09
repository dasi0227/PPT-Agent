package com.dasi.ppt.agent.domain.shared.gateway;

import com.dasi.ppt.agent.domain.agent.model.entity.CancellationSignal;
import com.dasi.ppt.agent.domain.setting.model.entity.ModelConfigSettings;
import com.dasi.ppt.agent.domain.shared.exception.LlmCallException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.List;

public interface ILlmGateway {

    LlmResponse call(LlmRequest llmRequest, CancellationSignal cancellation) throws LlmCallException;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class LlmRequest {
        private List<Message> messages;
        private List<ToolDefinition> toolDefinitions;
        private List<ModelConfigSettings> modelConfigs;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    class LlmResponse {
        private AssistantMessage assistantMessage;
        private List<Usage> usages;
    }
}
