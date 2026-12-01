package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.agent.model.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.model.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.model.enumeration.ToolResultStatus;
import com.dasi.ppt.agent.domain.agent.model.enumeration.RunActivity;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Builder
@Getter
public class RunDetailVo {
    private RunStatus runStatus;
    private RunMode runMode;
    private String model;
    private List<String> authorizedSlideIds;
    private String revision;
    private RunUsageVo usage;
    private long activeDurationMs;
    private Long activeSince;
    private long createdAt;
    private long updatedAt;
    private ExecutionFailureVo failure;
    private RunActivity activity;
    private String commentary;
    private List<PendingInteractionVo> pending;
    private List<RunMessageVo> messages;

    @Builder
    @Getter
    public static class RunMessageVo {
        private String id;
        private String seq;
        private MessageType messageType;
        private long createdAt;
        private String text;
        private String name;
        private RunChangesVo.ChangeTargetVo target;
        private String toolCallId;
        private ToolResultStatus toolResultStatus;
        private Boolean hasDetail;
    }

    @Builder
    @Getter
    public static class RunUsageVo {
        private long inputTokens;
        private long outputTokens;
        private long totalTokens;
        private long callCount;
    }

    @Builder
    @Getter
    public static class PendingInteractionVo {
        private String toolCallId;
        private InteractionType interactionType;
        private String version;
    }

    @Builder
    @Getter
    public static class ExecutionFailureVo {
        private String errorCode;
        private String message;
    }
}
