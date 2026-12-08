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
public final class ScopeInteraction extends Interaction<ScopeInteraction.Form, ScopeInteraction.Answer> {

    @Override
    public InteractionType getInteractionType() {
        return InteractionType.SCOPE;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Form {
        private String reason;
        private List<String> current;
        private List<String> proposed;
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
