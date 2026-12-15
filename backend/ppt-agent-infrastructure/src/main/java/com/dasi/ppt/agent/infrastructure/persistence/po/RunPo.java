package com.dasi.ppt.agent.infrastructure.persistence.po;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class RunPo {

    private String id;
    private String projectId;
    private String sessionId;
    private String runMode;
    private String model;
    private String runScope;
    private String runStatus;
    private String responseMessageId;
    private String changes;
    private String error;
    private long inputTokens;
    private long outputTokens;
    private long totalTokens;
    private int callCount;
    private long activeDuration;
    private long activeSince;
    private long createdAt;
    private long updatedAt;
}
