package com.dasi.ppt.agent.interfaces.controller.interaction.dto;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import lombok.Getter;

@Getter
public class AnswerScopeDto {
    private String runId;
    private String toolCallId;
    private String version;
    private ToolDecision toolDecision;
    private String feedback;
}
