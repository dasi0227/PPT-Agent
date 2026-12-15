package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.IntentDecision;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tools.jackson.databind.JsonNode;

import java.util.Map;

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
    private IntentDecision intentDecision;
    private InstructionStatus instructionStatus;
    private Integer contextPosition;
    private long createdAt;

    private boolean finalResponse;
    private Map<String, byte[]> images;

    public boolean isAcceptedInstruction() {
        return messageType == MessageType.INSTRUCTION
                && instructionStatus == InstructionStatus.SENT
                && intentDecision != null
                && intentDecision.isAllowed();
    }
}
