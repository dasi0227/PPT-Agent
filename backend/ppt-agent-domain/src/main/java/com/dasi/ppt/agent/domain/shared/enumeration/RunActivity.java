package com.dasi.ppt.agent.domain.shared.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RunActivity {
    PREPARING("preparing"),
    ANALYZING("analyzing"),
    PLANNING("planning"),
    READING("reading"),
    EDITING("editing"),
    RENDERING("rendering"),
    REVIEWING("reviewing"),
    EXECUTING("executing"),
    RETRYING("retrying");

    @JsonValue
    private final String value;

    @JsonCreator
    public static RunActivity fromValue(String value) {
        for (RunActivity candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(RunActivity.class, value);
    }
}
