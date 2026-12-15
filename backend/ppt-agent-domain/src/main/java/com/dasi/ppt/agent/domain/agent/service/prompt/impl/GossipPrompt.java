package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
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

    private final String REPLIER_SYSTEM = load("subagent/replier.md");

    public GossipPrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String userInstruction;   // 用户指令
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(REPLIER_SYSTEM, input.getUserInstruction());
    }
}
