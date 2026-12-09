package com.dasi.ppt.agent.domain.agent.service.interaction.impl;

import com.dasi.ppt.agent.domain.agent.service.interaction.Interaction;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Getter
@Builder
public class ScopeInteraction implements Interaction<ScopeInteraction.Form, ScopeInteraction.Answer> {

    private final Form form;
    private final CompletableFuture<Answer> future = new CompletableFuture<>();

    @Override
    public Answer await() {
        return future.join();
    }

    @Override
    public boolean complete(Answer answer) {
        return future.complete(answer);
    }

    @Override
    public boolean cancel() {
        return future.cancel(false);
    }

    @Override
    public InteractionType getInteractionType() {
        return InteractionType.SCOPE;
    }

    @Override
    public Class<Answer> getAnswerType() {
        return Answer.class;
    }

    @Override
    public void validate(Answer answer) {
        if (answer.getInteractionDecision() == null) {
            throw invalid("审批决定不能为空");
        }
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Form {
        private String reason;
        private List<String> current;
        private List<String> proposal;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Answer {
        private InteractionDecision interactionDecision;
        private String feedback;
    }
}
