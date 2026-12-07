package com.dasi.ppt.agent.domain.agent.service.tool.impl.edithtml;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class EditHtmlRequest extends Tool.ToolRequest {

    private final String slideId;
    private final String content;
    private final List<Edit> edits;

    @Getter
    @Builder
    public static class Edit {

        private final String oldText;
        private final String newText;
    }
}
