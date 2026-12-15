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
public class MessagePo {

    private String id;
    private String sessionId;
    private String runId;
    private int seq;
    private String messageType;
    private String content;
    private String raw;
    private String toolCallId;
    private String instructionDecision;
    private String instructionStatus;
    private Integer contextPosition;
    private long createdAt;
    private boolean finalResponse;
}
