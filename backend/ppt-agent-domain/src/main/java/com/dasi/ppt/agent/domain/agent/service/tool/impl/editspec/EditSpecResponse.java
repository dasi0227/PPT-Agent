package com.dasi.ppt.agent.domain.agent.service.tool.impl.editspec;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Spec;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class EditSpecResponse extends Tool.ToolResponse {

    private final Spec content;
}
