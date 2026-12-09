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

@Component("edit_html")
@RequiredArgsConstructor
public class EditHtml implements Tool<EditHtml.Request> {

    @Getter
    @SuperBuilder
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private String slideId;
        private String content;
        private List<Edit> edits;

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Edit {
            private String oldText;
            private String newText;
        }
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
