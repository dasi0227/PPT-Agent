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
public class PolishPrompt extends PromptAssembler<PolishPrompt.Input, List<Message>> {

    private final String ACTION_POLISH = load("action/polish.md");

    public PolishPrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String originalDraft;               // 用户原稿
        private String previousDraft;               // 上版草稿
        private String revisionInstruction;         // 修订指令
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(
                ACTION_POLISH,
                wrap("original_draft", input.getOriginalDraft()),
                wrap("previous_draft", input.getPreviousDraft()),
                wrap("revision_instruction", input.getRevisionInstruction()));
    }
}
