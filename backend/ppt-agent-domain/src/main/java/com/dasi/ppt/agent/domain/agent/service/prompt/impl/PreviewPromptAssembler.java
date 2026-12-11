package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.tool.impl.RenderSlide;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PreviewPromptAssembler implements PromptAssembler<RenderSlide.PreviewInput, String> {

    private final ResourceLoader resourceLoader;

    @Override
    public String assemble(RenderSlide.PreviewInput previewInput) {
        throw new UnsupportedOperationException();
    }
}
