package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.SessionMessage;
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
public class RenamePromptAssembler implements PromptAssembler<RenamePromptAssembler.Input, List<Message>> {

    private final ResourceLoader resourceLoader;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private String currentTitle;
        private List<SessionMessage> history;
        private String userInstruction;
    }

    @Override
    public List<Message> assemble(Input renameInput) {
        throw new UnsupportedOperationException();
    }
}
