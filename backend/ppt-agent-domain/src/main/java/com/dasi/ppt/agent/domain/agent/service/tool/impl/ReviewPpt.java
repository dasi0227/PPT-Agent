package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("review_ppt")
@RequiredArgsConstructor
public class ReviewPpt implements Tool<ReviewPpt.Request> {

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String demand;
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private String result;
    }

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }
}
