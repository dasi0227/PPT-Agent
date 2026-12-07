package com.dasi.ppt.agent.domain.agent.service.tool.enumeration;

import com.dasi.ppt.agent.domain.shared.exception.InvalidEnumValueException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ToolError {
    TOOL_EXECUTE_FAIL("TOOL_EXECUTE_FAIL"),
    TOOL_CALL_INVALID("TOOL_CALL_INVALID"),
    TOOL_ARGUMENT_INVALID("TOOL_ARGUMENT_INVALID"),
    NOT_FOUND("NOT_FOUND"),
    OUT_OF_SCOPE("OUT_OF_SCOPE"),
    RENDER_FAILED("RENDER_FAILED");

    @JsonValue
    private final String value;

    @JsonCreator
    public static ToolError fromValue(String value) {
        for (ToolError candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw new InvalidEnumValueException(ToolError.class, value);
    }
}
