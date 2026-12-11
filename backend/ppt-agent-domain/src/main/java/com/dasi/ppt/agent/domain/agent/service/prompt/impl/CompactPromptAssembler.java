package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CompactPromptAssembler implements PromptAssembler<CompactPromptAssembler.Input, List<Message>> {

    private final ResourceLoader resourceLoader;

    @Override
    public List<Message> assemble(Input compactInput) {
        throw new UnsupportedOperationException();
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String previousSummary;
        private List<com.dasi.ppt.agent.domain.agent.model.entity.Message> compressedContext;
        private List<com.dasi.ppt.agent.domain.agent.model.entity.Message> retainedContext;
    }
}
