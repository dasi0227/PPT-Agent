package com.dasi.ppt.agent.interfaces.controller.execution.dto;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AppendActionDto {
    private String sessionId;
    private ActionType actionType;
    private String requestId;
    private String text;
    private String baseActionId;
    private String feedback;
    private String branchRevision;
}
