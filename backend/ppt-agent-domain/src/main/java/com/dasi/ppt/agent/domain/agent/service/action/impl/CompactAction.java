package com.dasi.ppt.agent.domain.agent.service.action.impl;

import com.dasi.ppt.agent.domain.agent.service.action.Action;
import com.dasi.ppt.agent.domain.agent.service.context.ContextCompactor;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("compact")
@RequiredArgsConstructor
public class CompactAction implements Action<CompactAction.Request> {

    private final ContextCompactor contextCompactor;

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends ActionRequest {
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends ActionResponse {
        private String title;
        private String content;
        private long beforeTokens;
        private long afterTokens;
        private long maxTokens;

        @JsonIgnore
        private List<String> retainedMessageIds;
    }

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }
}
