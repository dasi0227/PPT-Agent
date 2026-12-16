package com.dasi.ppt.agent.domain.shared.exception;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;

public class GatewayException extends AppException {

    public GatewayException(ErrorCode errorCode, String message) {
        this(errorCode, message, null);
    }

    public GatewayException(ErrorCode errorCode, String message, Throwable cause) {
        super(errorCode, message, cause);
    }
}
