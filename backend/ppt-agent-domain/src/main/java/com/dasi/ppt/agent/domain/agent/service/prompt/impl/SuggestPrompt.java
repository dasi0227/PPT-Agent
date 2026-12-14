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
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Component
public class SuggestPrompt extends PromptAssembler<SuggestPrompt.Input, List<Message>> {

    private final String ACTION_SUGGEST = loadFileContent("action/suggest.md");

    public SuggestPrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck projectContext;
        private Plan currentPlan;
        private List<SessionMessage> history;
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(ACTION_SUGGEST,
                wrap("project_context", formatDeck(input.getProjectContext())),
                wrap("current_plan", objectMapper.writeValueAsString(input.getCurrentPlan())),
                wrap("conversation_history", formatDialogue(input.getHistory())));
    }
}
