package com.dasi.ppt.agent.domain.agent.service.interaction.impl;

import com.dasi.ppt.agent.domain.agent.service.interaction.Interaction;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

@SuperBuilder
public final class QuestionInteraction extends Interaction<QuestionInteraction.Form, QuestionInteraction.Answer> {

    @Override
    public InteractionType getInteractionType() {
        return InteractionType.QUESTION;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Form {
        private List<Question> questions;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Question {
        private String id;
        private String question;
        private String reason;
        private List<Option> options;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Option {
        private String id;
        private String label;
        private String description;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Answer {
        private List<QuestionAnswer> answers;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class QuestionAnswer {
        private String questionId;
        private String selectedOptionId;
        private String customText;
        private Boolean skipped;
    }
}
