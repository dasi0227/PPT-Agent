package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("run_command")
@RequiredArgsConstructor
public class RunCommand implements Tool<RunCommand.Request> {

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String command;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private Integer exitCode;
        private String stdout;
        private String stderr;
    }

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }
}
