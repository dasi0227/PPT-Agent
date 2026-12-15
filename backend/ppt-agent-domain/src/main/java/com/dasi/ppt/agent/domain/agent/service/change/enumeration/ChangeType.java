package com.dasi.ppt.agent.domain.agent.service.change.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ChangeType {
    ADDED("added"),
    MODIFIED("modified"),
    DELETED("deleted");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ChangeType fromValue(String value) {
        for (ChangeType candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(ChangeType.class, value);
    }
}
