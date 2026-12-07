package com.dasi.ppt.agent.domain.agent.service.tool.impl.renderslide;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class RenderSlideRequest extends Tool.ToolRequest {

    private final String slideId;
    private final Boolean assessQuality;
}
