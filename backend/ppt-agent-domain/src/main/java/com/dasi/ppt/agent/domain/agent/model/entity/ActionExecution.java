package com.dasi.ppt.agent.domain.agent.model.entity;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ActionExecution {
    private String id;
    private String operationId;
    private String sessionId;
    private String runId;
    private long seq;
    private ActionType actionType;
    private ActionStatus actionStatus;
    private JsonNode input;
    private JsonNode result;
    private JsonNode error;
    private long createdAt;
}
