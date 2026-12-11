package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class IntentPromptAssembler implements PromptAssembler<IntentPromptAssembler.Input, String> {

    private final ResourceLoader resourceLoader;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private List<SessionMessage> history;
        private boolean hasExplicitReferences;
        private String userInput;
    }

    @Override
    public String assemble(Input intentInput) {
        throw new UnsupportedOperationException();
    }
}
