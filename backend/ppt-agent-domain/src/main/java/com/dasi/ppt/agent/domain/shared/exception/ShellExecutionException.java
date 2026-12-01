package com.dasi.ppt.agent.domain.shared.exception;

import lombok.Getter;

@Getter
public class ShellExecutionException extends RuntimeException {

    private final String errorCode;

    public ShellExecutionException(String errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
