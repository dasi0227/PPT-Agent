package com.dasi.ppt.agent.domain.agent.service.tool.impl.runcommand;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("run_command")
public class RunCommandTool implements Tool<RunCommandRequest> {

    @Override
    public ToolResponse execute(RunCommandRequest runCommandRequest) {
        throw new UnsupportedOperationException();
    }
}
