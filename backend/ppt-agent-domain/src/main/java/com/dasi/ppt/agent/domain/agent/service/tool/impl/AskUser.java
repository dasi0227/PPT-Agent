package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("ask_user")
@RequiredArgsConstructor
public class AskUser implements Tool<AskUser.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {
        private final List<Question> questions;
        @Getter
        @Builder
        public static class Question {
            private final String question;
            private final String reason;
            private final List<Option> options;
        }
        @Getter
        @Builder
        public static class Option {
            private final String label;
            private final String description;
        }
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {
        private final List<String> answers;
    }
}
