package com.dasi.ppt.agent.domain.agent.service.tool;

import com.dasi.ppt.agent.domain.agent.model.enumeration.Decision;
import com.dasi.ppt.agent.domain.agent.model.enumeration.ToolResultStatus;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

@Getter
@SuperBuilder
public abstract class ToolResponse {

    private final ToolResultStatus toolResultStatus;
    private final String resultCode;
    private final String reason;
    private final String correction;
    private final Decision decision;
    private final String feedback;
}
