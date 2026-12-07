package com.dasi.ppt.agent.interfaces.controller.interaction.dto;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

@Getter
public class AnswerPermissionDto {
    @NotBlank
    private String runId;
    @NotBlank
    private String toolCallId;
    @NotBlank
    private String version;
    @NotNull
    private ToolDecision toolDecision;
    private String feedback;
}
