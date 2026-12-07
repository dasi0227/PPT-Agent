package com.dasi.ppt.agent.domain.agent.service.tool.impl.askuser;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class AskUserRequest extends Tool.ToolRequest {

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
