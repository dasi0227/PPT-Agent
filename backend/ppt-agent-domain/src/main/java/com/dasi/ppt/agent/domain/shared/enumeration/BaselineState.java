package com.dasi.ppt.agent.domain.shared.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum BaselineState {
    MISSING("missing"),
    UNTRACKED("untracked"),
    FRESH("fresh"),
    STALE("stale");

    @JsonValue
    private final String value;

    @JsonCreator
    public static BaselineState fromValue(String value) {
        for (BaselineState candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(BaselineState.class, value);
    }

    public static BaselineState resolve(String currentHash, String baselineHash) {
        if (currentHash == null) return MISSING;
        if (baselineHash == null) return UNTRACKED;
        return currentHash.equals(baselineHash) ? FRESH : STALE;
    }
}
