package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewIssue;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewMismatch;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;
import com.dasi.ppt.agent.domain.project.model.enumeration.FileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import com.dasi.ppt.agent.interfaces.controller.interaction.vo.InteractionFormVo;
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
        private InteractionFormVo.InteractionRequestVo request;
        private InteractionFormVo.InteractionAnswerVo answer;
        private List<String> appliedScope;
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
