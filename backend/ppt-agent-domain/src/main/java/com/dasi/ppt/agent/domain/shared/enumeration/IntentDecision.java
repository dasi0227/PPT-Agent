package com.dasi.ppt.agent.domain.shared.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum IntentDecision {
    TASK("task"),
    GOSSIP("gossip"),
    DISCLOSURE("disclosure"),
    BYPASS("bypass"),
    IRRELEVANT("irrelevant");

    @JsonValue
    private final String value;

    public boolean isAllowed() {
        return this == TASK || this == GOSSIP;
    }

    @JsonCreator
    public static IntentDecision fromValue(String value) {
        for (IntentDecision candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(IntentDecision.class, value);
    }
}
