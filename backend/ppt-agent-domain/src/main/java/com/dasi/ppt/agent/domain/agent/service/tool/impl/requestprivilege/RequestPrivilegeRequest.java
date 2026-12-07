package com.dasi.ppt.agent.domain.agent.service.tool.impl.requestprivilege;

import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

import java.util.List;

@Getter
@SuperBuilder
public class RequestPrivilegeRequest extends Tool.ToolRequest {

    private final String reason;
    private final List<String> slideIds;
}
