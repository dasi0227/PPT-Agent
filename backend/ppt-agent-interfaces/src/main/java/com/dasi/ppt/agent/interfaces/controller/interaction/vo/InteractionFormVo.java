package com.dasi.ppt.agent.interfaces.controller.interaction.vo;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class InteractionFormVo {
    private InteractionType interactionType;
    private String version;
    @JsonUnwrapped
    private InteractionRequestVo request;

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class QuestionVo {
        private String id;
        private String question;
        private String reason;
        private List<QuestionOptionVo> options;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class QuestionOptionVo {
        private String id;
        private String label;
        private String description;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PlanFormVo {
        private String content;
        private List<String> steps;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PermissionFormVo {
        private String command;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ScopeFormVo {
        private String reason;
        private List<String> current;
        private List<String> proposed;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class InteractionRequestVo {
        private List<QuestionVo> questions;
        private PlanFormVo plan;
        private PermissionFormVo permission;
        private ScopeFormVo scopeForm;
        private FileType resource;
        private JsonNode base;
        private JsonNode proposal;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class InteractionAnswerVo {
        private List<QuestionAnswerVo> answers;
        private ToolDecision toolDecision;
        private String feedback;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class QuestionAnswerVo {
        private String questionId;
        private String selectedOptionId;
        private String customText;
        private Boolean skipped;
    }
}
