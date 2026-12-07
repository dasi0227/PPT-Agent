package com.dasi.ppt.agent.domain.agent.service.tool.impl.editspec;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("edit_spec")
public class EditSpecTool implements Tool<EditSpecRequest> {

    @Override
    public ToolResponse execute(EditSpecRequest editSpecRequest) {
        throw new UnsupportedOperationException();
    }
}
