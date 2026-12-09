package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewIssue;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewMismatch;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewStatus;
import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionDecision;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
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
public class ToolDetailVo {
    private JsonNode arguments;
    private ToolResultVo result;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolResultVo {
        private ToolStatus toolStatus;
        private JsonNode content;
        private String reason;
        private List<ToolChangedTargetVo> targets;
        private ToolImageVo image;
        private List<LoadedResourceVo> resources;
        private ToolCommandVo command;
        private ToolInteractionVo interaction;
        private PreviewAssessmentVo preview;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolChangedTargetVo {
        private FileType part;
        private String path;
        private String slideId;
        private ChangeStatus changeStatus;
        private RunChangesVo.ChangeDiffVo diff;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolImageVo {
        private String url;
        private String slideId;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class LoadedResourceVo {
        private AssetType assetType;
        private String id;
        private String name;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolCommandVo {
        private String text;
        private Integer exitCode;
        private String stdoutPreview;
        private String stderrPreview;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ToolInteractionVo {
        private InteractionType interactionType;
        private InteractionRequestVo request;
        private InteractionAnswerVo answer;
        private List<String> appliedScope;
    }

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
        private InteractionDecision interactionDecision;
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

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PreviewAssessmentVo {
        private String slideId;
        private PreviewStatus previewStatus;
        private PreviewScoresVo scores;
        private PreviewJudgesVo judges;
        private String reason;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PreviewScoresVo {
        private double contentCoverage;
        private double expressionClarity;
        private double requirementAdherence;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PreviewJudgesVo {
        private PreviewMismatch mismatch;
        private PreviewIssue issue;
    }
}
