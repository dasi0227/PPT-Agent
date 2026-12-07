package com.dasi.ppt.agent.domain.agent.service.tool.impl.editoutline;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("edit_outline")
public class EditOutlineTool implements Tool<EditOutlineRequest> {

    @Override
    public ToolResponse execute(EditOutlineRequest editOutlineRequest) {
        throw new UnsupportedOperationException();
    }
}
