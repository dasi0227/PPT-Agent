package com.dasi.ppt.agent.domain.agent.service.tool.impl.requestprivilege;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import org.springframework.stereotype.Component;

@Component("request_privilege")
public class RequestPrivilegeTool implements Tool<RequestPrivilegeRequest> {

    @Override
    public ToolResponse execute(RequestPrivilegeRequest requestPrivilegeRequest) {
        throw new UnsupportedOperationException();
    }
}
