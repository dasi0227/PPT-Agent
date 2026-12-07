package com.dasi.ppt.agent.domain.agent.service.tool.impl.reviewppt;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class ReviewPptRequest extends Tool.ToolRequest {

    private final String demand;
}
