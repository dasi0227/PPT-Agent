package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Constraint;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("edit_constraint")
public class EditConstraintTool implements Tool<EditConstraintTool.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {

        @JsonProperty("type")
        private final String constraintType;
        private final List<String> prohibitions;
        private final List<String> requirements;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {

        private final Constraint content;
    }
}
