package com.dasi.ppt.agent.domain.shared.exception;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;

public class BusinessException extends AppException {

    private BusinessException(ErrorCode errorCode, String message) {
        super(errorCode, message, null);
    }

    public static BusinessException invalid(String message) {
        return new BusinessException(ErrorCode.INVALID_ARGUMENT, message);
    }

    public static BusinessException invalid(Class<? extends Enum<?>> enumType, String value) {
        return invalid(enumType.getSimpleName() + " 的取值无效：" + value);
    }

    public static BusinessException fail(ErrorCode errorCode) {
        return new BusinessException(errorCode, errorCode.getDefaultMessage());
    }
}
