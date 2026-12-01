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
public class ActionPo {

    private String id;
    private String operationId;
    private String sessionId;
    private String runId;
    private long seq;
    private String actionType;
    private String actionStatus;
    private String input;
    private String result;
    private String error;
    private long createdAt;
}
