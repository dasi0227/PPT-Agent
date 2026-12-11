package com.dasi.ppt.agent.domain.agent.service.input.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InputReferenceType {
    SKILL("skill"),
    COMPONENT("component"),
    SLIDE("slide"),
    IMAGE("image"),
    DOM("dom");

    @JsonValue
    private final String value;

    @JsonCreator
    public static InputReferenceType fromValue(String value) {
        for (InputReferenceType candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(InputReferenceType.class, value);
    }
}
