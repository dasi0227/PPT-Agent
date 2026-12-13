package com.dasi.ppt.agent.domain.agent.service.prompt.impl;

import com.dasi.ppt.agent.domain.agent.service.prompt.PromptAssembler;
import com.dasi.ppt.agent.domain.project.model.entity.Constraint;
import com.dasi.ppt.agent.domain.project.model.entity.Meta;
import com.dasi.ppt.agent.domain.project.model.entity.Spec;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class PreviewPrompt extends PromptAssembler<PreviewPrompt.Input, String> {

    private static final String DECISION_PREVIEW = loadFileContent("jev/preview.md");

    private final ObjectMapper objectMapper;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Input {
        private Meta meta;
        private Constraint constraint;
        private Spec spec;
        private String html;
    }

    @Override
    public String assemble(Input input) {
        return String.join("\n\n",
                DECISION_PREVIEW,
                wrapContentInTag("meta", objectMapper.writeValueAsString(input.getMeta())),
                wrapContentInTag("constraint", objectMapper.writeValueAsString(input.getConstraint())),
                wrapContentInTag("spec", objectMapper.writeValueAsString(input.getSpec())),
                wrapContentInTag("html", input.getHtml()));
    }
}
