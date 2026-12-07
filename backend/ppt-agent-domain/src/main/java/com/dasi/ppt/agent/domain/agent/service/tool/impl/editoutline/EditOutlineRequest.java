package com.dasi.ppt.agent.domain.agent.service.tool.impl.editoutline;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Builder;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class EditOutlineRequest extends Tool.ToolRequest {

    private final String content;
    private final List<Edit> edits;

    @Getter
    @Builder
    public static class Edit {

        private final String oldText;
        private final String newText;
    }
}
