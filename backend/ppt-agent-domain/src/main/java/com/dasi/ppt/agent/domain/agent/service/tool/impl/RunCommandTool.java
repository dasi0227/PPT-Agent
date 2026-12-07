package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("run_command")
public class RunCommandTool implements Tool<RunCommandTool.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {

        private final String command;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {

        private final Integer exitCode;
        private final String stdout;
        private final String stderr;
    }
}
