package com.dasi.ppt.agent.domain.agent.service.action.entity;

import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionStatus;
import com.dasi.ppt.agent.domain.agent.service.action.enumeration.ActionType;
import lombok.*;
import tools.jackson.databind.JsonNode;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ActionRecord {
    private String id;
    private String operationId;
    private String projectId;
    private String sessionId;
    private String runId;
    private int seq;
    private ActionType actionType;
    private ActionStatus actionStatus;
    private JsonNode input;
    private JsonNode result;
    private JsonNode error;
    private long createdAt;
}
