package com.dasi.ppt.agent.domain.shared.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum MessageType {
    INSTRUCTION("instruction"),
    ASSISTANT("assistant"),
    THINKING("thinking"),
    TOOL_CALL("tool_call"),
    TOOL_RESULT("tool_result"),
    RUNTIME("runtime"),
    SUMMARY("summary");

    @JsonValue
    private final String value;

    @JsonCreator
    public static MessageType fromValue(String value) {
        for (MessageType candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(MessageType.class, value);
    }
}
