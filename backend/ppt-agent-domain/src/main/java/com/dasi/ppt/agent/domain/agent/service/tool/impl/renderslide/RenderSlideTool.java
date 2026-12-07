package com.dasi.ppt.agent.domain.agent.service.tool.impl.renderslide;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("render_slide")
public class RenderSlideTool implements Tool<RenderSlideRequest> {

    @Override
    public ToolResponse execute(RenderSlideRequest renderSlideRequest) {
        throw new UnsupportedOperationException();
    }
}
