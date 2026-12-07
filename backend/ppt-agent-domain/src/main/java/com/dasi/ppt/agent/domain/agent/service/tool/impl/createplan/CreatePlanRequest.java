package com.dasi.ppt.agent.domain.agent.service.tool.impl.createplan;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class CreatePlanRequest extends Tool.ToolRequest {

    private final String content;
    private final List<String> steps;
}
