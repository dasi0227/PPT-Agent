package com.dasi.ppt.agent.domain.agent.model.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum StepStatus {
    PENDING("pending"),
    PROCESSING("processing"),
    COMPLETED("completed");

    @JsonValue
    private final String value;

    @JsonCreator
    public static StepStatus fromValue(String value) {
        for (StepStatus candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(StepStatus.class, value);
    }
}
