package com.dasi.ppt.agent.domain.agent.service.action.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ActionStatus {
    RUNNING("running"),
    FAILED("failed"),
    COMPLETED("completed"),
    CANCELLED("cancelled");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ActionStatus fromValue(String value) {
        for (ActionStatus candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(ActionStatus.class, value);
    }
}
