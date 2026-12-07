package com.dasi.ppt.agent.domain.agent.service.tool.impl.editmeta;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class EditMetaRequest extends Tool.ToolRequest {

    private final String title;
    private final String audience;
    private final String goal;
    private final String language;
    private final String count;
}
