package com.dasi.ppt.agent.interfaces.handler;

import com.dasi.ppt.agent.domain.shared.exception.BusinessException;
import com.dasi.ppt.agent.domain.shared.enumeration.ErrorCode;
import com.dasi.ppt.agent.domain.shared.exception.GatewayException;
import com.dasi.ppt.agent.interfaces.controller.asset.AssetController;
import com.dasi.ppt.agent.interfaces.controller.export.ExportController;
import com.dasi.ppt.agent.interfaces.controller.file.FileController;
import com.dasi.ppt.agent.interfaces.controller.interaction.InteractionController;
import com.dasi.ppt.agent.interfaces.controller.project.ProjectController;
import com.dasi.ppt.agent.interfaces.controller.session.SessionController;
import com.dasi.ppt.agent.interfaces.controller.setting.SettingController;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartException;

@Slf4j
@RestControllerAdvice(assignableTypes = {AssetController.class, ExportController.class, FileController.class, InteractionController.class, SettingController.class, ProjectController.class, SessionController.class})
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ErrorResponse businessError(BusinessException ex, HttpServletRequest httpRequest) {
        log.warn("业务请求失败：path={}，code={}，message={}", httpRequest.getRequestURI(), ex.getErrorCode().getValue(), ex.getMessage(), ex);
        return ErrorResponse.of(ex.getErrorCode(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ErrorResponse validationError(MethodArgumentNotValidException ex, HttpServletRequest httpRequest) {
        String message = ex.getBindingResult().getAllErrors().get(0).getDefaultMessage();
        log.warn("参数校验失败：path={}，code={}，message={}", httpRequest.getRequestURI(), ErrorCode.INVALID_ARGUMENT.getValue(), message, ex);
        return ErrorResponse.of(ErrorCode.INVALID_ARGUMENT, message);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, ServletRequestBindingException.class,
            MultipartException.class, InvalidParameterException.class})
    public ErrorResponse invalidRequest(Exception ex, HttpServletRequest httpRequest) {
        log.warn("请求解析失败：path={}，code={}，message={}", httpRequest.getRequestURI(), ErrorCode.INVALID_ARGUMENT.getValue(), ex.getMessage(), ex);
        return ErrorResponse.of(ErrorCode.INVALID_ARGUMENT);
    }

    @ExceptionHandler(GatewayException.class)
    public ResponseEntity<ErrorResponse> gatewayError(GatewayException ex, HttpServletRequest httpRequest) {
        if (ex.getErrorCode() != ErrorCode.RENDER_UNAVAILABLE) {
            return ResponseEntity.ok(internalError(ex, httpRequest));
        }
        log.warn("渲染服务失败：path={}", httpRequest.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ErrorResponse.of(ErrorCode.INTERNAL_ERROR, ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ErrorResponse internalError(Exception ex, HttpServletRequest httpRequest) {
        log.error("内部错误：path={}，code={}", httpRequest.getRequestURI(), ErrorCode.INTERNAL_ERROR.getValue(), ex);
        return ErrorResponse.of(ErrorCode.INTERNAL_ERROR);
    }
}
