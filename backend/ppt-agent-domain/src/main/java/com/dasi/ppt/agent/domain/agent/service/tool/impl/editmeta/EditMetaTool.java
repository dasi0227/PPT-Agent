package com.dasi.ppt.agent.domain.agent.service.tool.impl.editmeta;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("edit_meta")
public class EditMetaTool implements Tool<EditMetaRequest> {

    @Override
    public ToolResponse execute(EditMetaRequest editMetaRequest) {
        throw new UnsupportedOperationException();
    }
}
