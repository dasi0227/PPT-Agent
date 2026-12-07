package com.dasi.ppt.agent.domain.agent.service.tool.impl.runcommand;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class RunCommandRequest extends Tool.ToolRequest {

    private final String command;
}
