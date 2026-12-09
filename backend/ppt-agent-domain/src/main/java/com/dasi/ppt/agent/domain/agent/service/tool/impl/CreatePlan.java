package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("create_plan")
@RequiredArgsConstructor
public class CreatePlan implements Tool<CreatePlan.Request> {

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String content;
        private List<String> steps;
    }

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
    }

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }
}
