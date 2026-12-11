package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.context.ContextService;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CreatePromptAssembler implements PromptAssembler<ContextService.Turn, List<Message>> {

    private final ResourceLoader resourceLoader;

    @Override
    public List<Message> assemble(ContextService.Turn turn) {
        throw new UnsupportedOperationException();
    }
}
