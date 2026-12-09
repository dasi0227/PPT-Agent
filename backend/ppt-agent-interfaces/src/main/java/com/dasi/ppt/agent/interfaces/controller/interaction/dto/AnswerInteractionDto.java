package com.dasi.ppt.agent.interfaces.controller.interaction.dto;

import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AnswerInteractionDto {
    @NotBlank
    private String runId;
    @NotBlank
    private String toolCallId;
    @NotNull
    private InteractionType interactionType;
    @NotNull
    private JsonNode answer;
}
