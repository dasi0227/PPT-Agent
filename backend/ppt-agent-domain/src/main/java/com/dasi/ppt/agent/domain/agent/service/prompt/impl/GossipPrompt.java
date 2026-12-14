package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Component
public class GossipPrompt extends PromptAssembler<GossipPrompt.Input, List<Message>> {

    private final String REPLIER_SYSTEM = loadFileContent("subagent/replier.md");

    public GossipPrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String userInput;
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(REPLIER_SYSTEM,
                wrap("current_user_input", input.getUserInput()));
    }
}
