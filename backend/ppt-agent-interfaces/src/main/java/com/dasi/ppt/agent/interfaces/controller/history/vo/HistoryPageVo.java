package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.InstructionDecision;
import com.dasi.ppt.agent.domain.agent.model.enumeration.InstructionReferenceType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.project.model.enumeration.ChangeStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class HistoryPageVo {
    private String revision;
    private String nextBefore;
    private List<HistoryItemVo> items;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class HistoryItemVo {
        private String seq;
        private long createdAt;
        private RunHistoryVo run;
        @JsonProperty("command")
        private ActionHistoryVo action;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RunHistoryVo {
        private String id;
        private RunStatus runStatus;
        private List<String> authorizedSlideIds;
        private long activeDurationMs;
        @Builder.Default
        private Integer totalTokens = 0;
        private RunDetailVo.ExecutionFailureVo failure;
        private List<HistoryInstructionVo> instructions;
        private HistoryReplyVo response;
        private List<ChangeSummaryVo> changes;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionHistoryVo {
        private String id;
        private String operationId;
        private ActionType actionType;
        private ActionStatus actionStatus;
        private Integer phase;
        private RunDetailVo.ExecutionFailureVo failure;
        private String lastSuccessId;
        private ActionSummaryResultVo result;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class HistoryInstructionVo {
        private String id;
        private String text;
        private long createdAt;
        private InstructionStatus instructionStatus;
        private InstructionDecision instructionDecision;
        private List<PublicReferenceVo> references;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class HistoryReplyVo {
        private String id;
        private String text;
        private long createdAt;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PublicReferenceVo {
        private InstructionReferenceType referenceType;
        private String assetId;
        private String slideId;
        private String attachmentId;
        private String originalName;
        private String selectionId;
        private Integer markerNo;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionSummaryResultVo {
        private String title;
        private Long beforeTokens;
        private Long afterTokens;
        private Long maxTokens;
        private Boolean empty;
        private String hash;
        private String branch;
        private Integer filesChanged;
        private Integer insertions;
        private Integer deletions;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ChangeSummaryVo {
        private RunChangesVo.ChangeTargetVo target;
        private ChangeStatus changeStatus;
        private Integer insertions;
        private Integer deletions;
    }
}
