package com.dasi.ppt.agent.domain.agent.model.entity;

import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionDecision;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.agent.model.enumeration.MessageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

@Builder
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SessionMessage {
    private String id;
    private String sessionId;
    private String runId;
    private int seq;
    private MessageType messageType;
    private JsonNode content;
    private JsonNode raw;
    private String toolCallId;
    private InstructionDecision instructionDecision;
    private InstructionStatus instructionStatus;
    private Integer contextPosition;
    private long createdAt;
}
