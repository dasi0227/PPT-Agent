package com.dasi.ppt.agent.interfaces.controller.interaction.dto;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import lombok.Getter;
import tools.jackson.databind.JsonNode;

@Getter
public class AnswerResourceDto {
    private String runId;
    private String toolCallId;
    private String version;
    private ToolDecision toolDecision;
    private JsonNode draft;
    private String feedback;
}
