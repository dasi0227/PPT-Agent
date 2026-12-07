package com.dasi.ppt.agent.domain.agent.service.tool.impl.editoutline;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class EditOutlineResponse extends Tool.ToolResponse {

    private final String content;
}
