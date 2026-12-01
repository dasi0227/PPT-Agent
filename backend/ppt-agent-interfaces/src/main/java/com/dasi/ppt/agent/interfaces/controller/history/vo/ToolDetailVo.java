package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.agent.model.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewIssue;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewMismatch;
import com.dasi.ppt.agent.domain.agent.model.enumeration.PreviewStatus;
import com.dasi.ppt.agent.domain.agent.model.enumeration.ToolResultStatus;
import com.dasi.ppt.agent.domain.asset.model.enumeration.AssetType;
import com.dasi.ppt.agent.domain.project.model.enumeration.DeckFileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import com.dasi.ppt.agent.interfaces.controller.interaction.vo.InteractionFormVo;
import lombok.Builder;
import lombok.Getter;
import tools.jackson.databind.JsonNode;

import java.util.List;

@Builder
@Getter
public class ToolDetailVo {
    private JsonNode arguments;
    private ToolResultVo result;

    @Builder
    @Getter
    public static class ToolResultVo {
        private ToolResultStatus toolResultStatus;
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
    public static class ToolChangedTargetVo {
        private DeckFileType part;
        private String path;
        private String slideId;
        private ChangeStatus changeStatus;
        private RunChangesVo.ChangeDiffVo diff;
    }

    @Builder
    @Getter
    public static class ToolImageVo {
        private String source;
        private String url;
        private String slideId;
    }

    @Builder
    @Getter
    public static class LoadedResourceVo {
        private AssetType assetType;
        private String id;
        private String name;
    }

    @Builder
    @Getter
    public static class ToolCommandVo {
        private String text;
        private Integer exitCode;
        private String stdoutPreview;
        private String stderrPreview;
    }

    @Builder
    @Getter
    public static class ToolInteractionVo {
        private InteractionType interactionType;
        private InteractionFormVo.InteractionRequestVo request;
        private InteractionFormVo.InteractionAnswerVo answer;
        private List<String> appliedScope;
    }

    @Builder
    @Getter
    public static class PreviewAssessmentVo {
        private String slideId;
        private PreviewStatus previewStatus;
        private PreviewScoresVo scores;
        private PreviewJudgesVo judges;
        private String reason;
    }

    @Builder
    @Getter
    public static class PreviewScoresVo {
        private double contentCoverage;
        private double expressionClarity;
        private double requirementAdherence;
    }

    @Builder
    @Getter
    public static class PreviewJudgesVo {
        private PreviewMismatch mismatch;
        private PreviewIssue issue;
    }
}
