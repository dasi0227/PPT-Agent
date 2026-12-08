package com.dasi.ppt.agent.domain.agent.service.interaction.impl;

import com.dasi.ppt.agent.domain.agent.service.interaction.Interaction;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import tools.jackson.databind.JsonNode;

@SuperBuilder
public final class EditInteraction extends Interaction<EditInteraction.Form, EditInteraction.Answer> {

    @Override
    public InteractionType getInteractionType() {
        return InteractionType.EDIT;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Form {
        private FileType resource;
        private JsonNode base;
        private JsonNode proposal;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Answer {
        private ToolDecision toolDecision;
        private JsonNode draft;
        private String feedback;
    }
}
