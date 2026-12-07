package com.dasi.ppt.agent.domain.agent.service.tool.impl.updateplan;

import com.dasi.ppt.agent.domain.agent.model.entity.PlanStep;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class UpdatePlanRequest extends Tool.ToolRequest {

    private final List<PlanStep> steps;
}
