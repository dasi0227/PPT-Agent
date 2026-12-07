package com.dasi.ppt.agent.domain.agent.service.tool.impl.runcommand;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public class RunCommandResponse extends Tool.ToolResponse {

    private final Integer exitCode;
    private final String stdout;
    private final String stderr;
}
