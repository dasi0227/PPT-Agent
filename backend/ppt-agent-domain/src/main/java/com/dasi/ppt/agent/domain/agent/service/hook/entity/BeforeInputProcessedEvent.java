package com.dasi.ppt.agent.domain.agent.service.hook.entity;

import com.dasi.ppt.agent.domain.agent.service.run.entity.RunConfig;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BeforeInputProcessedEvent {
    private String projectId;
    private String sessionId;
    private String runId;
    private SessionMessage instruction;
    private List<SessionMessage> history;
    private String sessionTitle;
    private RunConfig runConfig;
}
