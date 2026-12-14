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
public class CompactPrompt extends PromptAssembler<CompactPrompt.Input, List<Message>> {

    private final String ACTION_COMPACT = loadFileContent("action/compact.md");

    public CompactPrompt(ObjectMapper objectMapper) {
        super(objectMapper);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String previousSummary;
        private List<SessionMessage> compressedContext;
        private List<SessionMessage> retainedContext;
    }

    @Override
    public List<Message> assemble(Input input) {
        return buildMessages(ACTION_COMPACT,
                wrap("previous_summary", input.getPreviousSummary()),
                wrap("compressed_context", formatSession(input.getCompressedContext())),
                wrap("retained_context", formatSession(input.getRetainedContext())));
    }
}
