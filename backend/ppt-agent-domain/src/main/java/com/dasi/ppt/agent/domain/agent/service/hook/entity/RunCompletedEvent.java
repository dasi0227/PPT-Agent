package com.dasi.ppt.agent.domain.agent.service.hook.entity;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunConfig;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class RunCompletedEvent {
    private String projectId;
    private String sessionId;
    private String runId;
    private String lastInstructionId;
    private RunConfig runConfig;
}
