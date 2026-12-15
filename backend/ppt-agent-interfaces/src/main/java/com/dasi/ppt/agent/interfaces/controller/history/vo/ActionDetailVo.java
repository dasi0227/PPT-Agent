package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ActionDetailVo {
    private int revision;
    private String operationId;
    private String runId;
    private ActionType actionType;
    private ActionStatus actionStatus;
    private long createdAt;
    private Integer phase;
    private ActionInputVo input;
    private String lastSuccessId;
    private ActionResultVo result;
    private RunDetailVo.ExecutionFailureVo failure;

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionInputVo {
        private String text;
        private String baseActionId;
        private String feedback;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ActionResultVo {
        private String title;
        private String content;
        private Boolean changed;
        private List<String> requests;
        private Integer beforeTokens;
        private Integer afterTokens;
        private Integer maxTokens;
        private Boolean empty;
        private String hash;
        private String branch;
        private List<String> items;
        private Integer filesChanged;
        private Integer insertions;
        private Integer deletions;
        private Long committedAt;
    }
}
