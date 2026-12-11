package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.BeforeInputProcessedEvent;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RechristenPromptAssembler implements PromptAssembler<BeforeInputProcessedEvent, String> {

    private final ResourceLoader resourceLoader;

    @Override
    public String assemble(BeforeInputProcessedEvent beforeInputProcessedEvent) {
        throw new UnsupportedOperationException();
    }
}
