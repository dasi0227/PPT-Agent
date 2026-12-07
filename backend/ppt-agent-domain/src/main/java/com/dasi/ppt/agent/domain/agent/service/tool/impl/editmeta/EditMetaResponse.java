package com.dasi.ppt.agent.domain.agent.service.tool.impl.editmeta;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Meta;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class EditMetaResponse extends Tool.ToolResponse {

    private final Meta content;
}
