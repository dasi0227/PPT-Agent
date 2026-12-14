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
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Component
public class HandoffPrompt extends PromptAssembler<HandoffPrompt.Input, List<Message>> {

    private final String ACTION_HANDOFF = loadFileContent("action/handoff.md");

    public HandoffPrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck projectContext;
        private List<SessionMessage> history;
        private String lastRevision;
        private String revisionFeedback;
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(ACTION_HANDOFF,
                wrap("project_context", formatDeck(input.getProjectContext())),
                wrap("conversation_history", formatDialogue(input.getHistory())),
                wrap("last_revision", input.getLastRevision()),
                wrap("revision_feedback", input.getRevisionFeedback()));
    }
}
