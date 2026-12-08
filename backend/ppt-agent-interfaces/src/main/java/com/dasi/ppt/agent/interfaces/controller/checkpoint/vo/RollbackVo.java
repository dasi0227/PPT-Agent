package com.dasi.ppt.agent.interfaces.controller.checkpoint.vo;

import com.dasi.ppt.agent.domain.agent.model.enumeration.InstructionReferenceType;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.interfaces.controller.execution.dto.AppendRunDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class RollbackVo {
    private String revision;
    private RollbackInputVo input;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RollbackInputVo {
        private String text;
        private List<FullReferenceVo> references;
        private RunMode runMode;
        private String model;
        private InitialScopeVo initialScope;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class InitialScopeVo {
        private String currentSlideId;
        private List<String> slideIds;
        private List<String> chapterIds;
        private List<String> sectionIds;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FullReferenceVo {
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
        private AppendRunDto.DomRegionDto region;
    }
}
