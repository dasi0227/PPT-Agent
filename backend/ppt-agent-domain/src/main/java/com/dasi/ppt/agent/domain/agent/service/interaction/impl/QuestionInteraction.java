package com.dasi.ppt.agent.domain.agent.service.interaction.impl;

import com.dasi.ppt.agent.domain.agent.service.interaction.Interaction;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.invalid;

@Getter
@Builder
public class QuestionInteraction implements Interaction<QuestionInteraction.Form, QuestionInteraction.Answer> {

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
        return InteractionType.QUESTION;
    }

    @Override
    public Class<Answer> getAnswerType() {
        return Answer.class;
    }

    @Override
    public void validate(Answer answer) {
        List<Question> questions = getForm().getQuestions();
        if (answer.getAnswers() == null || answer.getAnswers().size() != questions.size()) {
            throw invalid("必须按题逐一作答，每题恰好一次");
        }
        Map<String, Question> questionMap = new HashMap<>();
        for (Question question : questions) {
            questionMap.put(question.getId(), question);
        }
        Set<String> answeredIds = new HashSet<>();
        for (QuestionAnswer item : answer.getAnswers()) {
            if (item == null || item.getQuestionId() == null || item.getQuestionId().isBlank()) {
                throw invalid("题目 ID 不能为空");
            }
            Question question = questionMap.get(item.getQuestionId());
            if (question == null) {
                throw invalid("未知题目 ID：" + item.getQuestionId());
            }
            if (!answeredIds.add(item.getQuestionId())) {
                throw invalid("题目不能重复作答：" + item.getQuestionId());
            }
            boolean hasOption = item.getSelectedOptionId() != null && !item.getSelectedOptionId().isBlank();
            boolean hasCustom = item.getCustomText() != null && !item.getCustomText().isBlank();
            boolean skipped = Boolean.TRUE.equals(item.getSkipped());
            int filled = (hasOption ? 1 : 0) + (hasCustom ? 1 : 0) + (skipped ? 1 : 0);
            if (filled != 1) {
                throw invalid("每题必须在选项、自填文本和跳过中三选一：" + item.getQuestionId());
            }
            if (hasOption && (question.getOptions() == null || question.getOptions().stream().noneMatch(option -> item.getSelectedOptionId().equals(option.getId())))) {
                throw invalid("选项不存在：" + item.getSelectedOptionId());
            }
        }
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
