package com.dasi.ppt.agent.domain.shared.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum SessionChangeArea {
    HISTORY("history"),
    RUN("run"),
    ACTIONS("commands"),
    PLAN("plan"),
    SUGGESTIONS("suggestions"),
    CONTEXT("context"),
    CHECKPOINTS("checkpoints");

    @JsonValue
    private final String value;

    @JsonCreator
    public static SessionChangeArea fromValue(String value) {
        for (SessionChangeArea candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(SessionChangeArea.class, value);
    }
}
