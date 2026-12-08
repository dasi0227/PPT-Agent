package com.dasi.ppt.agent.interfaces.controller.execution.dto;

import com.dasi.ppt.agent.domain.agent.model.enumeration.InstructionReferenceType;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.project.model.enumeration.DecorationPosition;
import com.dasi.ppt.agent.domain.project.model.enumeration.DecorationType;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor(onConstructor_ = @JsonCreator)
public class AppendRunDto {

    private String sessionId;
    private String runId;
    private String messageId;
    private String text;
    private RunMode runMode;
    private String model;
    private RunScopeDto runScope;
    private List<InstructionReferenceDto> references;
    private String branchRevision;

    @JsonIgnore
    @Setter(lombok.AccessLevel.NONE)
    private boolean scopeProvided;

    public void setRunScope(RunScopeDto runScopeDto) {
        this.scopeProvided = true;
        this.runScope = runScopeDto;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RunScopeDto {
        private String currentSlideId;
        private List<String> slideIds;
        private List<String> chapterIds;
        private List<String> sectionIds;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class InstructionReferenceDto {
        private InstructionReferenceType referenceType;
        private String assetId;
        private String slideId;
        private String attachmentId;
        private String originalName;
        private String selectionId;
        private Integer markerNo;
        private String html;
        private String htmlHash;
        private String comment;
        private DomRegionDto region;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DomRegionDto {
        private String regionType;
        private CanvasRectDto rect;
        private List<DomTargetDto> targets;
        private List<DomDecorationDto> decorations;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DomTargetDto {
        private String targetId;
        private String tag;
        private DomFingerprintDto fingerprint;
        private CanvasRectDto rect;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DomDecorationDto {
        private DecorationType decorationType;
        private DecorationPosition placement;
        private String text;
        private CanvasRectDto rect;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DomFingerprintDto {
        private String tag;
        private int siblingIndex;
        private String stableId;
        private List<String> classes;
        private List<DomAncestorDto> ancestors;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class DomAncestorDto {
        private String tag;
        private String stableId;
        private String classSummary;
        private int siblingIndex;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class CanvasRectDto {
        private double x;
        private double y;
        private double width;
        private double height;
    }
}
