package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionDecision;
import com.dasi.ppt.agent.domain.agent.service.input.enumeration.InstructionStatus;
import com.dasi.ppt.agent.domain.shared.enumeration.MessageType;
import com.fasterxml.jackson.annotation.JsonIgnore;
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
    private InstructionDecision instructionDecision;
    private InstructionStatus instructionStatus;
    private Integer contextPosition;
    private long createdAt;

    @JsonIgnore
    private boolean finalResponse;

    // 仅在组装本轮上下文时加载，不写入消息正文或检查点
    @JsonIgnore
    private Map<String, byte[]> images;

    @JsonIgnore
    public boolean isAcceptedInstruction() {
        return messageType == MessageType.INSTRUCTION && instructionStatus == InstructionStatus.SENT
                && instructionDecision != null && instructionDecision.isAllowed();
    }
}
