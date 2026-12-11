package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.input.InstructionReference;
import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.project.model.entity.Deck;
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
public class ModePromptAssembler implements PromptAssembler<ModePromptAssembler.Input, List<Message>> {

    private final ResourceLoader resourceLoader;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private RunState runState;
        private List<SessionMessage> history;
        private List<InstructionReference> references;
        private Deck deck;
    }

    @Override
    public List<Message> assemble(Input modeInput) {
        throw new UnsupportedOperationException();
    }
}
