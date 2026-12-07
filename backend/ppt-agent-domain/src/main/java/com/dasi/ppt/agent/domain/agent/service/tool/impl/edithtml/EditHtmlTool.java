package com.dasi.ppt.agent.domain.agent.service.tool.impl.edithtml;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("edit_html")
public class EditHtmlTool implements Tool<EditHtmlRequest> {

    @Override
    public ToolResponse execute(EditHtmlRequest editHtmlRequest) {
        throw new UnsupportedOperationException();
    }
}
