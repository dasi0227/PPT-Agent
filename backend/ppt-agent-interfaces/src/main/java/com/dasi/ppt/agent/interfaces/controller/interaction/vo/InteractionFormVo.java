package com.dasi.ppt.agent.interfaces.controller.interaction.vo;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolDecision;
import com.dasi.ppt.agent.domain.agent.model.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.project.model.enumeration.DeckFileType;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.Builder;
import lombok.Getter;
import tools.jackson.databind.JsonNode;

import java.util.List;

@Builder
@Getter
public class InteractionFormVo {
    private InteractionType interactionType;
    private String version;
    @JsonUnwrapped
    private InteractionRequestVo request;

    @Getter
    public static class QuestionVo {
        private String id;
        private String question;
        private String reason;
        private List<QuestionOptionVo> options;
    }

    @Getter
    public static class QuestionOptionVo {
        private String id;
        private String label;
        private String description;
    }

    @Getter
    public static class PlanFormVo {
        private String content;
        private List<String> steps;
    }

    @Getter
    public static class PermissionFormVo {
        private String command;
    }

    @Getter
    public static class ScopeFormVo {
        private String reason;
        private List<String> current;
        private List<String> proposed;
    }

    @Getter
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class InteractionRequestVo {
        private List<QuestionVo> questions;
        private PlanFormVo plan;
        private PermissionFormVo permission;
        private ScopeFormVo scopeForm;
        private DeckFileType resource;
        private JsonNode base;
        private JsonNode proposal;
    }

    @Builder
    @Getter
    public static class InteractionAnswerVo {
        private List<QuestionAnswerVo> answers;
        private ToolDecision toolDecision;
        private String feedback;
    }

    @Builder
    @Getter
    public static class QuestionAnswerVo {
        private String questionId;
        private String selectedOptionId;
        private String customText;
        private Boolean skipped;
    }
}
