package com.dasi.ppt.agent.domain.agent.service.input.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ReferenceType {
    IMAGE("image"),
    DOM("dom");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ReferenceType fromValue(String value) {
        for (ReferenceType candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(ReferenceType.class, value);
    }
}
