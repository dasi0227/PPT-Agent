package com.dasi.ppt.agent.domain.agent.service.context.assembler;

import com.dasi.ppt.agent.domain.shared.gateway.IJevGateway;
import com.dasi.ppt.agent.domain.agent.service.context.PromptAssembler;
import com.dasi.ppt.agent.domain.agent.service.tool.impl.RenderSlide;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PreviewPromptAssembler implements PromptAssembler<RenderSlide.PreviewInput, IJevGateway.JevRequest> {

    private final ResourceLoader resourceLoader;

    @Override
    public IJevGateway.JevRequest assemble(RenderSlide.PreviewInput previewInput) {
        throw new UnsupportedOperationException();
    }
}
