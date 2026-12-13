package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CompactPrompt extends PromptAssembler<CompactPrompt.Input, List<Message>> {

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
    public List<Message> assemble(Input compactInput) {
        throw new UnsupportedOperationException();
    }
}
