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
    private String sessionId;
    private String runMode;
    private String model;
    private String runScope;
    private String runStatus;
    private String changes;
    private String error;
    @Builder.Default
    private Integer inputTokens = 0;
    @Builder.Default
    private Integer outputTokens = 0;
    @Builder.Default
    private Integer totalTokens = 0;
    @Builder.Default
    private Integer callCount = 0;
    private long activeDuration;
    private Long activeSince;
    private long createdAt;
    private long updatedAt;
}
