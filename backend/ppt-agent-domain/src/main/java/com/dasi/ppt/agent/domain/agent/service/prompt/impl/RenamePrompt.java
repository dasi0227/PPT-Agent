package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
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
public class RenamePrompt extends PromptAssembler<RenamePrompt.Input, List<Message>> {

    private final String ACTION_RENAME = loadFileContent("action/rename.md");

    public RenamePrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String currentTitle;
        private List<SessionMessage> history;
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(ACTION_RENAME,
                wrap("current_title", input.getCurrentTitle()),
                wrap("conversation_history", formatDialogue(input.getHistory())));
    }
}
