package com.dasi.ppt.agent.domain.shared.exception;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import lombok.Getter;

@Getter
public abstract class AppException extends RuntimeException {

    private ErrorCode errorCode;

    protected AppException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
