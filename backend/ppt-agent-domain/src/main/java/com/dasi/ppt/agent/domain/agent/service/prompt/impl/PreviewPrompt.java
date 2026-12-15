package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.shared.gateway.IJevGateway.JevRequest;
import com.dasi.ppt.agent.domain.shared.entity.Constraint;
import com.dasi.ppt.agent.domain.shared.entity.Meta;
import com.dasi.ppt.agent.domain.shared.entity.Spec;
import com.dasi.ppt.agent.domain.shared.service.ImageService;
import io.github.premocloud.typesafe.Score;
import io.github.premocloud.typesafe.TypeSafeQuestion;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Component
public class PreviewPrompt extends PromptAssembler<PreviewPrompt.Input, JevRequest> {

    private final String DECISION_PREVIEW = load("jev/preview.md");

    public final String CONTENT_COVERAGE = "content_coverage";
    public final String EXPRESSION_CLARITY = "expression_clarity";
    public final String REQUIREMENT_ADHERENCE = "requirement_adherence";

    private final Map<String, TypeSafeQuestion> questions = Map.of(
            CONTENT_COVERAGE, Score.of(
                    "How fully does the slide present its intended message and required supporting material?",
                    "Misses the intended message or most of the required material",
                    "Covers part of the message with major gaps",
                    "Covers the message with minor gaps",
                    "Fully presents the message and all required supporting material"),
            EXPRESSION_CLARITY, Score.of(
                    "How easily can the audience understand the message from the wording, reading order, and visual hierarchy?",
                    "Confusing wording, reading order, or hierarchy; the message is hard to find",
                    "Understandable only with noticeable effort",
                    "Clear overall with minor friction",
                    "Immediately clear wording, reading order, and visual hierarchy"),
            REQUIREMENT_ADHERENCE, Score.of(
                    "How closely does the rendered slide follow the explicit requirements in meta, constraint, and spec that apply to this page?",
                    "Violates most of the applicable explicit requirements",
                    "Meets some requirements but misses key ones",
                    "Meets nearly all requirements with minor deviations",
                    "Follows all applicable explicit requirements"));

    public PreviewPrompt(ObjectMapper objectMapper, ImageService imageService) {
        super(objectMapper, imageService);
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Meta meta;                          // 基本信息
        private Constraint constraint;              // 全局约束
        private Spec spec;                          // 设计稿
        private String html;                        // 幻灯片
        private byte[] screenshot;                  // 渲染图
    }

    @Override
    public JevRequest assemble(Input input) {
        String text = String.join("\n\n",
                DECISION_PREVIEW,
                wrap("meta", objectMapper.writeValueAsString(input.getMeta())),
                wrap("constraint", objectMapper.writeValueAsString(input.getConstraint())),
                wrap("spec", objectMapper.writeValueAsString(input.getSpec())),
                wrap("html", input.getHtml()));
        return JevRequest.builder()
                .text(text)
                .image(input.getScreenshot())
                .questions(questions)
                .build();
    }
}
