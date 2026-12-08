package com.dasi.ppt.agent.interfaces.controller.interaction.dto;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AnswerResourceDto {
    private String runId;
    private String toolCallId;
    private String version;
    private ToolDecision toolDecision;
    private JsonNode draft;
    private String feedback;
}
