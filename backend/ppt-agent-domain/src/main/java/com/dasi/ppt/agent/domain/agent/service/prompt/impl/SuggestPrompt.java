package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.Plan;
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
public class SuggestPrompt extends PromptAssembler<SuggestPrompt.Input, List<Message>> {

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck projectContext;
        private Plan currentPlan;
        private List<SessionMessage> history;
        private String userInstruction;
    }

    @Override
    public List<Message> assemble(Input suggestInput) {
        throw new UnsupportedOperationException();
    }
}
