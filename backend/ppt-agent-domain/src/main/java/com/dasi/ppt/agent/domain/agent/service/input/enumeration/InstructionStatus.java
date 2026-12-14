package com.dasi.ppt.agent.domain.agent.service.input.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InstructionStatus {
    QUEUED("queued"),
    SENT("sent");

    @JsonValue
    private final String value;

    public boolean isSent() {
        return this == SENT;
    }

    @JsonCreator
    public static InstructionStatus fromValue(String value) {
        for (InstructionStatus candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(InstructionStatus.class, value);
    }
}
