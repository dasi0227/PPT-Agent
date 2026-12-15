package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.project.model.enumeration.DiffRowType;
import com.dasi.ppt.agent.domain.agent.service.change.enumeration.DiffType;
import com.dasi.ppt.agent.domain.agent.service.change.enumeration.ChangeType;
import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.enumeration.OutlineNodeType;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class RunChangesVo {
    private List<RunChangeDetailVo> items;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ChangeTargetVo {
        private FileType part;
        private String slideId;
        private String path;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RunChangeDetailVo {
        private ChangeTargetVo target;
        @JsonProperty("status")
        private ChangeType changeType;
        @JsonUnwrapped
        private ChangeDiffVo diff;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ChangeDiffVo {
        @JsonProperty("type")
        private DiffType diffType;
        private List<FieldDiffVo> fields;
        private List<OutlineDiffGroupVo> groups;
        private List<TextDiffHunkVo> hunks;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FieldDiffVo {
        private String field;
        private String label;
        private List<FieldDiffRowVo> rows;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class FieldDiffRowVo {
        private DiffRowType diffRowType;
        private String value;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class OutlineDiffGroupVo {
        private List<OutlineDiffRowVo> rows;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class OutlineDiffRowVo {
        private DiffRowType diffRowType;
        private OutlineNodeType node;
        private int depth;
        private String title;
        private Integer order;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TextDiffHunkVo {
        private int oldStart;
        private int oldCount;
        private int newStart;
        private int newCount;
        private List<TextDiffRowVo> rows;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class TextDiffRowVo {
        private DiffRowType diffRowType;
        private String text;
        private Integer oldLine;
        private Integer newLine;
    }
}
