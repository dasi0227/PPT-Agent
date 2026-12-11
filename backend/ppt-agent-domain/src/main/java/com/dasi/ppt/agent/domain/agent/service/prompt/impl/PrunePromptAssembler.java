package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.model.entity.BeforeModelCallEvent;
import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrunePromptAssembler implements PromptAssembler<BeforeModelCallEvent, String> {

    private final ResourceLoader resourceLoader;

    @Override
    public String assemble(BeforeModelCallEvent beforeModelCallEvent) {
        throw new UnsupportedOperationException();
    }
}
