package com.dasi.ppt.agent.domain.shared.entity;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import lombok.Builder;
import lombok.Getter;

import static com.dasi.ppt.agent.domain.shared.exception.BusinessException.fail;

@Getter
@Builder
public class Document<T> {
    private T value;
    private String source;
    private String hash;

    public T getValue() {
        if (value == null && source != null) {
            throw fail(ErrorCode.ILLEGAL_STATE);
        }
        return value;
    }
}
