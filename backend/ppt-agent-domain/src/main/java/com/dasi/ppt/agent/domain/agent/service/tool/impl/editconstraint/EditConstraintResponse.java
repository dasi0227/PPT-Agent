package com.dasi.ppt.agent.domain.agent.service.tool.impl.editconstraint;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Constraint;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class EditConstraintResponse extends Tool.ToolResponse {

    private final Constraint content;
}
