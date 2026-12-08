package com.dasi.ppt.agent.domain.agent.service.interaction.impl;

import com.dasi.ppt.agent.domain.agent.service.interaction.Interaction;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@SuperBuilder
public final class PlanInteraction extends Interaction<PlanInteraction.Form, PlanInteraction.Answer> {

    @Override
    public InteractionType getInteractionType() {
        return InteractionType.PLAN;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Form {
        private String content;
        private List<String> steps;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Answer {
        private ToolDecision toolDecision;
        private String feedback;
    }
}
