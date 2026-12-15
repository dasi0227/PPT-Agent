package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.shared.entity.Deck;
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
public class HandoffPrompt extends PromptAssembler<HandoffPrompt.Input, List<Message>> {

    private final String ACTION_HANDOFF = load("action/handoff.md");

    public HandoffPrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck deck;                          // 文稿文件
        private List<SessionMessage> history;       // 对话历史
        private String previousDraft;               // 上版草稿
        private String revisionInstruction;         // 修订指令
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(ACTION_HANDOFF,
                wrap("current_deck", formatDeck(input.getDeck())),
                wrap("conversation_history", formatDialogue(input.getHistory())),
                wrap("previous_draft", input.getPreviousDraft()),
                wrap("revision_instruction", input.getRevisionInstruction()));
    }
}
