package com.dasi.ppt.agent.domain.agent.service.action.entity;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

@Getter
@Builder(toBuilder = true)
@AllArgsConstructor
@NoArgsConstructor
public class ActionRecord {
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
