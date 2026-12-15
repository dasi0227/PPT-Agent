package com.dasi.ppt.agent.domain.agent.service.hook.entity;

import com.dasi.ppt.agent.domain.agent.service.tool.enumeration.ToolType;
import com.dasi.ppt.agent.domain.shared.entity.SessionMessage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class BeforeModelCallEvent {
    private List<SessionMessage> history;
    private SessionMessage instruction;
    private Set<ToolType> allowedTools;
}
