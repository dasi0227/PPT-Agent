package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component("edit_outline")
public class EditOutlineTool implements Tool<EditOutlineTool.Request> {

    @Override
    public Response execute(Request request) {
        throw new UnsupportedOperationException();
    }

    @Getter
    @SuperBuilder
    public static class Request extends Tool.ToolRequest {

        private final String content;
        private final List<Edit> edits;

        @Getter
        @Builder
        public static class Edit {

            private final String oldText;
            private final String newText;
        }
    }

    @Getter
    @SuperBuilder
    public static class Response extends Tool.ToolResponse {

        private final String content;
    }
}
