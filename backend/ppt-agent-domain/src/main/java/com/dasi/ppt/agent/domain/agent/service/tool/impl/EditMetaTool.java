package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.project.model.entity.Meta;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

@Component("edit_meta")
public class EditMetaTool implements Tool<EditMetaTool.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {

        private final String title;
        private final String audience;
        private final String goal;
        private final String language;
        private final String count;
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {

        private final Meta content;
    }
}
