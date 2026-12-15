package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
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
public class RenamePrompt extends PromptAssembler<RenamePrompt.Input, List<Message>> {

    private final String ACTION_RENAME = load("action/rename.md");

    public RenamePrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String currentTitle;                // 会话标题
        private List<SessionMessage> history;       // 对话历史
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(ACTION_RENAME,
                wrap("current_title", input.getCurrentTitle()),
                wrap("conversation_history", formatDialogue(input.getHistory())));
    }
}
