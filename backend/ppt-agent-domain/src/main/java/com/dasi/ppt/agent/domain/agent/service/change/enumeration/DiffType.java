package com.dasi.ppt.agent.domain.agent.service.change.enumeration;

import com.dasi.ppt.agent.domain.shared.enumeration.FileType;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum DiffType {
    FIELDS("fields"),
    OUTLINE("outline"),
    TEXT("text");

    @JsonValue
    private final String value;

    @JsonCreator
    public static DiffType fromValue(String value) {
        for (DiffType candidate : values()) {
            if (candidate.value.equals(value)) {
                return candidate;
            }
        }
        throw BusinessException.invalid(DiffType.class, value);
    }

    public static DiffType fromFileType(FileType fileType) {
        return switch (fileType) {
            case META, CONSTRAINT, SPEC -> FIELDS;
            case OUTLINE -> OUTLINE;
            case HTML -> TEXT;
        };
    }
}
