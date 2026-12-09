package com.dasi.ppt.agent.domain.agent.service.interaction.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.InvalidEnumValueException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum InteractionDecision {
    APPROVE("approve"),
    REFUSE("refuse");

    @JsonValue
    private final String value;

    @JsonCreator
    public static InteractionDecision fromValue(String value) {
        for (InteractionDecision candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw new InvalidEnumValueException(InteractionDecision.class, value);
    }
}
