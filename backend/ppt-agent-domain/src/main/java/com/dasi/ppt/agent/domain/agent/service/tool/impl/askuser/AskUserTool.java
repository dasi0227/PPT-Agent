package com.dasi.ppt.agent.domain.agent.service.tool.impl.askuser;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("ask_user")
public class AskUserTool implements Tool<AskUserRequest> {

    @Override
    public ToolResponse execute(AskUserRequest askUserRequest) {
        throw new UnsupportedOperationException();
    }
}
