package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PolishPrompt extends PromptAssembler<PolishPrompt.Input, List<Message>> {

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String userDraft;
        private String lastRevision;
        private String revisionFeedback;
    }

    @Override
    public List<Message> assemble(Input polishInput) {
        throw new UnsupportedOperationException();
    }
}
