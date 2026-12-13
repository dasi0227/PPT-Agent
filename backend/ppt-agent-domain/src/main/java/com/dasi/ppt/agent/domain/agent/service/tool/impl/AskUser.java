package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("ask_user")
@RequiredArgsConstructor
public class AskUser implements Tool<AskUser.Request> {

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private List<Question> questions;

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Question {
            private String question;
            private String reason;
            private List<Option> options;
        }

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Option {
            private String label;
            private String description;
        }
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private List<String> answers;
    }

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }
}
