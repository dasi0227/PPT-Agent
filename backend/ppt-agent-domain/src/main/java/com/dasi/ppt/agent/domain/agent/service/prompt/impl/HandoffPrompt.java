package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.project.model.entity.Deck;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class HandoffPrompt extends PromptAssembler<HandoffPrompt.Input, List<Message>> {

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck projectContext;
        private List<SessionMessage> history;
        private String lastRevision;
        private String revisionFeedback;
        private String userInstruction;
    }

    @Override
    public List<Message> assemble(Input handoffInput) {
        throw new UnsupportedOperationException();
    }
}
