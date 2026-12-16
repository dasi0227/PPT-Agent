package com.dasi.ppt.agent.domain.agent.service.tool.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ToolStatus {
    COMPLETED("completed"),
    BLOCKED("blocked"),
    FAILED("failed"),
    CANCELLED("cancelled");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ToolStatus fromValue(String value) {
        for (ToolStatus candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(ToolStatus.class, value);
    }
}
