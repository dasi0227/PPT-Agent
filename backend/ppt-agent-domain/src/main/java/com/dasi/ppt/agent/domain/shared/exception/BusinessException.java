package com.dasi.ppt.agent.domain.shared.exception;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import lombok.Getter;

@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    private BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public static BusinessException invalid() {
        return invalid(ErrorCode.INVALID_ARGUMENT.getDefaultMessage());
    }

    public static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_ARGUMENT, message);
    }

    public static BusinessException invalid(Class<? extends Enum<?>> enumType, String value) {
        return invalid(enumType.getSimpleName() + " 的取值无效：" + value);
    }

    public static BusinessException illegal() {
        return illegal(ErrorCode.ILLEGAL_STATE.getDefaultMessage());
    }

    public static BusinessException illegal(String message) {
        return new BusinessException(ErrorCode.ILLEGAL_STATE, message);
    }

    public static BusinessException notFound(ErrorCode errorCode) {
        return notFound(errorCode, errorCode.getDefaultMessage());
    }

    public static BusinessException notFound(ErrorCode errorCode, String message) {
        return new BusinessException(errorCode, message);
    }

    public static BusinessException conflict(ErrorCode errorCode) {
        return conflict(errorCode, errorCode.getDefaultMessage());
    }

    public static BusinessException conflict(ErrorCode errorCode, String message) {
        return new BusinessException(errorCode, message);
    }

    public static BusinessException failed(ErrorCode errorCode, String message) {
        return new BusinessException(errorCode, message);
    }
}
