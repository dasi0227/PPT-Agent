package com.dasi.ppt.agent.domain.agent.service.run.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class RunStat {
    private long inputTokens;
    private long outputTokens;
    private long totalTokens;
    private long callCount;
    private long activeDuration;
    private long activeSince;
}
