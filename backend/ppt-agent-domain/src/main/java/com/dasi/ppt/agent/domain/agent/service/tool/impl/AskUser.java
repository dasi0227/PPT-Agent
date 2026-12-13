package com.dasi.ppt.agent.domain.agent.service.tool.impl;

import com.dasi.ppt.agent.domain.agent.service.interaction.InteractionExecutor;
import com.dasi.ppt.agent.domain.agent.service.interaction.impl.QuestionInteraction;
import com.dasi.ppt.agent.domain.agent.service.run.entity.RunState;
import com.dasi.ppt.agent.domain.agent.service.tool.Tool;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolError;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.OPTION_ID_PREFIX;
import static com.dasi.ppt.agent.domain.shared.constant.SystemConstant.QUESTION_ID_PREFIX;

@Component("ask_user")
@RequiredArgsConstructor
public class AskUser implements Tool<AskUser.Request> {

    private final InteractionExecutor interactionExecutor;

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Request extends Tool.ToolRequest {
        private List<Question> questions;

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Question {
            private String question;
            private String reason;
            private List<Option> options;
        }

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Option {
            private String label;
            private String description;
        }
    }

    @Getter
    @SuperBuilder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Response extends Tool.ToolResponse {
        private List<Answer> answers;

        @Getter
        @Builder
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Answer {
            private String question;
            private String answer;
            private boolean skipped;
        }
    }

    @Override
    public Response execute(Request request) {
        // 1. 解析上下文
        String toolCallId = request.getToolContext().getToolCall().id();
        RunState runState = request.getToolContext().getRunState();

        // 2. 逐题校验非空白与选项唯一性，并按顺序编号组装提问列表
        List<Request.Question> requestQuestions = request.getQuestions();
        List<QuestionInteraction.Question> questions = new ArrayList<>(requestQuestions.size());
        for (int questionIndex = 0; questionIndex < requestQuestions.size(); questionIndex++) {
            Request.Question requestQuestion = requestQuestions.get(questionIndex);
            String questionText = requestQuestion.getQuestion();
            String reasonText = requestQuestion.getReason();
            if (questionText.isBlank()) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason("第 " + (questionIndex + 1) + " 道题的 question 不能为空白。")
                        .correction("请为每道题提供完整的非空问题正文后重试。")
                        .build();
            }
            if (reasonText.isBlank()) {
                return Response.builder()
                        .toolStatus(ToolStatus.FAILED)
                        .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                        .reason("第 " + (questionIndex + 1) + " 道题的 reason 不能为空白。")
                        .correction("请为每道题补充非空的提问理由后重试。")
                        .build();
            }

            List<Request.Option> requestOptions = requestQuestion.getOptions();
            List<QuestionInteraction.Option> options = new ArrayList<>();
            if (requestOptions != null && !requestOptions.isEmpty()) {
                Set<String> seenLabels = new HashSet<>();
                for (int optionIndex = 0; optionIndex < requestOptions.size(); optionIndex++) {
                    Request.Option requestOption = requestOptions.get(optionIndex);
                    String label = requestOption.getLabel();
                    if (label.isBlank()) {
                        return Response.builder()
                                .toolStatus(ToolStatus.FAILED)
                                .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                                .reason("第 " + (questionIndex + 1) + " 道题的第 " + (optionIndex + 1) + " 个选项 label 不能为空白。")
                                .correction("请为所有预设选项提供非空且互不相同的 label 后重试。")
                                .build();
                    }
                    if (!seenLabels.add(label.trim())) {
                        return Response.builder()
                                .toolStatus(ToolStatus.FAILED)
                                .toolError(ToolError.TOOL_ARGUMENT_INVALID)
                                .reason("第 " + (questionIndex + 1) + " 道题存在重复的选项 label：" + label)
                                .correction("请确保同一道题内的选项 label 互不相同后重试。")
                                .build();
                    }
                    options.add(QuestionInteraction.Option.builder()
                            .id(OPTION_ID_PREFIX + (optionIndex + 1))
                            .label(label)
                            .description(requestOption.getDescription())
                            .build());
                }
            }

            questions.add(QuestionInteraction.Question.builder()
                    .id(QUESTION_ID_PREFIX + (questionIndex + 1))
                    .question(questionText)
                    .reason(reasonText)
                    .options(List.copyOf(options))
                    .build());
        }

        // 3. 构造提问交互表单，挂起并阻塞等待用户逐题答复
        QuestionInteraction.Form form = QuestionInteraction.Form.builder()
                .questions(List.copyOf(questions))
                .build();
        QuestionInteraction questionInteraction = QuestionInteraction.builder().form(form).build();
        QuestionInteraction.Answer answer = interactionExecutor.await(runState, toolCallId, questionInteraction);

        // 4. 按原提问顺序组装每题的题干、回答文本与跳过状态
        Map<String, QuestionInteraction.QuestionAnswer> answerMap = new HashMap<>(questions.size());
        for (QuestionInteraction.QuestionAnswer questionAnswer : answer.getAnswers()) {
            answerMap.put(questionAnswer.getQuestionId(), questionAnswer);
        }
        List<Response.Answer> answers = new ArrayList<>(questions.size());
        for (QuestionInteraction.Question question : questions) {
            QuestionInteraction.QuestionAnswer questionAnswer = answerMap.get(question.getId());
            if (Boolean.TRUE.equals(questionAnswer.getSkipped())) {
                answers.add(Response.Answer.builder()
                        .question(question.getQuestion())
                        .skipped(true)
                        .build());
                continue;
            }
            String answerText = null;
            String selectedOptionId = questionAnswer.getSelectedOptionId();
            if (selectedOptionId != null && !selectedOptionId.isBlank()) {
                for (QuestionInteraction.Option option : question.getOptions()) {
                    if (option.getId().equals(selectedOptionId)) {
                        answerText = option.getLabel();
                        break;
                    }
                }
            } else {
                answerText = questionAnswer.getCustomText();
            }
            answers.add(Response.Answer.builder()
                    .question(question.getQuestion())
                    .answer(answerText)
                    .skipped(false)
                    .build());
        }

        // 5. 返回按原题目顺序排列的答复结果
        return Response.builder()
                .toolStatus(ToolStatus.COMPLETED)
                .answers(List.copyOf(answers))
                .build();
    }
}
