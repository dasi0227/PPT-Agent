package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.project.model.enumeration.DeckFileType;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import com.dasi.ppt.agent.domain.project.model.enumeration.DiffRowType;
import com.dasi.ppt.agent.domain.project.model.enumeration.DiffType;
import com.dasi.ppt.agent.domain.project.model.enumeration.OutlineNodeType;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Builder
@Getter
public class RunChangesVo {
    private List<RunChangeDetailVo> items;

    @Builder
    @Getter
    public static class ChangeTargetVo {
        private DeckFileType part;
        private String slideId;
        private String path;
    }

    @Builder
    @Getter
    public static class RunChangeDetailVo {
        private ChangeTargetVo target;
        private ChangeStatus changeStatus;
        @JsonUnwrapped
        private ChangeDiffVo diff;
    }

    @Builder
    @Getter
    public static class ChangeDiffVo {
        private DiffType diffType;
        private List<FieldDiffVo> fields;
        private List<OutlineDiffGroupVo> groups;
        private List<TextDiffHunkVo> hunks;
        private String reason;
    }

    @Builder
    @Getter
    public static class FieldDiffVo {
        private String field;
        private String label;
        private List<FieldDiffRowVo> rows;
    }

    @Builder
    @Getter
    public static class FieldDiffRowVo {
        private DiffRowType diffRowType;
        private String value;
    }

    @Builder
    @Getter
    public static class OutlineDiffGroupVo {
        private List<OutlineDiffRowVo> rows;
    }

    @Builder
    @Getter
    public static class OutlineDiffRowVo {
        private DiffRowType diffRowType;
        private OutlineNodeType node;
        private int depth;
        private String title;
        private Integer order;
    }

    @Builder
    @Getter
    public static class TextDiffHunkVo {
        private int oldStart;
        private int oldCount;
        private int newStart;
        private int newCount;
        private List<TextDiffRowVo> rows;
    }

    @Builder
    @Getter
    public static class TextDiffRowVo {
        private DiffRowType diffRowType;
        private String text;
        private Integer oldLine;
        private Integer newLine;
    }
}
