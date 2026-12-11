package com.dasi.ppt.agent.interfaces.handler;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Builder
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class ErrorResponse {
    private Error error;

    public static ErrorResponse of(ErrorCode errorCode) {
        return of(errorCode, errorCode.getDefaultMessage());
    }

    public static ErrorResponse of(ErrorCode errorCode, String message) {
        return ErrorResponse.builder()
                .error(Error.builder()
                        .errorCode(errorCode.getValue())
                        .message(message)
                        .build())
                .build();
    }

    @Builder
    @Getter
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Error {
        private String errorCode;
        private String message;
    }
}
