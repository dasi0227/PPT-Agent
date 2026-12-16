package com.dasi.ppt.agent.domain.agent.service.tool.enumeration;

import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.AppException;
import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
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
        throw BusinessException.invalid(ToolError.class, value);
    }

    /** 判断渲染调用的异常能否作为渲染失败反馈给模型。 */
    public static boolean isRenderFailure(AppException ex) {
        return (ex instanceof BusinessException && ex.getErrorCode() == ErrorCode.INVALID_ARGUMENT)
                || (ex instanceof GatewayException && ex.getErrorCode() == ErrorCode.RENDER_UNAVAILABLE);
    }
}
