package com.nqt.nutelyt_be.exception;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.nqt.nutelyt_be.constant.ErrorCode;
import com.nqt.nutelyt_be.model.response.APIResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.Arrays;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(GlobalException.class)
    ResponseEntity<APIResponse<Object>> global(GlobalException ex) {
        ErrorCode ec = ex.getErrorCode() == null ? ErrorCode.UNCATEGORIZED_EXCEPTION : ex.getErrorCode();
        if (ec.getStatus().is5xxServerError()) log.error("Application error code={} message={}", ec.name(), ex.getMessage(), ex);
        else log.warn("Application error code={} message={}", ec.name(), ex.getMessage());
        return response(ec.getStatus(), hasText(ex.getMessage()) ? ex.getMessage() : ec.getMessage(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<APIResponse<Object>> validation(MethodArgumentNotValidException ex) {
        var errors = ex.getBindingResult().getFieldErrors().stream().map(e -> e.getField()+": "+e.getDefaultMessage()).toList();
        return response(HttpStatus.BAD_REQUEST, "Validation error", errors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    ResponseEntity<APIResponse<Object>> methodValidation(HandlerMethodValidationException ex) {
        var errors = ex.getAllErrors().stream().map(e -> e.getDefaultMessage()).toList();
        return response(HttpStatus.BAD_REQUEST, "Validation error", errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<APIResponse<Object>> malformed(HttpMessageNotReadableException ex) {
        InvalidFormatException format = findCause(ex, InvalidFormatException.class);
        if (format != null && format.getTargetType() != null && format.getTargetType().isEnum()) {
            String allowed = Arrays.toString(format.getTargetType().getEnumConstants());
            return response(HttpStatus.BAD_REQUEST, "Invalid enum value. Allowed: "+allowed, null);
        }
        return response(HttpStatus.BAD_REQUEST, "Invalid request body", null);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<APIResponse<Object>> unexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", null);
    }

    private ResponseEntity<APIResponse<Object>> response(HttpStatus status, String message, Object data) {
        return ResponseEntity.status(status).body(APIResponse.response(status.value(), message, data, false));
    }
    private boolean hasText(String s){ return s != null && !s.isBlank(); }
    private <T extends Throwable> T findCause(Throwable t, Class<T> type) {
        Throwable cur=t; while(cur!=null){ if(type.isInstance(cur)) return type.cast(cur); cur=cur.getCause(); } return null;
    }
}
