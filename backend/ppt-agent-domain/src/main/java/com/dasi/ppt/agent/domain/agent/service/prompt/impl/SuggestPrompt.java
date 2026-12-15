package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.shared.entity.Plan;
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
public class SuggestPrompt extends PromptAssembler<SuggestPrompt.Input, List<Message>> {

    private final String ACTION_SUGGEST = load("action/suggest.md");

    public SuggestPrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Deck deck;                          // 文稿文件
        private Plan plan;                          // 执行计划
        private List<SessionMessage> history;       // 对话历史
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(ACTION_SUGGEST,
                wrap("current_deck", formatDeck(input.getDeck())),
                wrap("current_plan", objectMapper.writeValueAsString(input.getPlan())),
                wrap("conversation_history", formatDialogue(input.getHistory())));
    }
}
