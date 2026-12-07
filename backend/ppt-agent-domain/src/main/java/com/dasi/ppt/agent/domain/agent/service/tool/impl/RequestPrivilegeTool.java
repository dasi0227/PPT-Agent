package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("request_privilege")
public class RequestPrivilegeTool implements Tool<RequestPrivilegeTool.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {

        private final String reason;
        private final List<String> slideIds;
    }

    @SuperBuilder
    public static class Response extends Tool.ToolResponse {
    }
}
