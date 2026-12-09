package com.dasi.ppt.agent.interfaces.controller.history.vo;

import com.dasi.ppt.agent.domain.agent.service.interaction.enumeration.InteractionType;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunMode;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunStatus;
import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolStatus;
import com.dasi.ppt.agent.domain.agent.service.run.enumeration.RunActivity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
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
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RunMessageVo {
        private String id;
        private String seq;
        private MessageType messageType;
        private long createdAt;
        private String text;
        private String name;
        private RunChangesVo.ChangeTargetVo target;
        private String toolCallId;
        private ToolStatus toolStatus;
        private Boolean hasDetail;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class RunUsageVo {
        @Builder.Default
        private Integer inputTokens = 0;
        @Builder.Default
        private Integer outputTokens = 0;
        @Builder.Default
        private Integer totalTokens = 0;
        @Builder.Default
        private Integer callCount = 0;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class PendingInteractionVo {
        private String toolCallId;
        private InteractionType interactionType;
        private String version;
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class ExecutionFailureVo {
        private String errorCode;
        private String message;
    }
}
