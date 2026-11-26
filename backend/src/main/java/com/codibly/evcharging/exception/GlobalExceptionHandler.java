package com.codibly.evcharging.exception;

import jakarta.validation.ConstraintViolationException;
import java.sql.SQLException;
import java.time.Clock;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String PG_EXCLUSION_VIOLATION_SQL_STATE = "23P01";

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException ex) {
        return buildError(ex.getStatus(), ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<ApiError> handleMissingHeader(MissingRequestHeaderException ex) {
        String code = "X-Client-Id".equalsIgnoreCase(ex.getHeaderName())
                ? "MISSING_CLIENT_ID"
                : "MISSING_HEADER";
        return buildError(HttpStatus.BAD_REQUEST, code, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String code = "X-Client-Id".equalsIgnoreCase(ex.getName())
                ? "INVALID_CLIENT_ID"
                : "INVALID_PARAMETER";
        return buildError(HttpStatus.BAD_REQUEST, code,
                "Invalid value for parameter '" + ex.getName() + "'");
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            ConstraintViolationException.class,
            MissingServletRequestParameterException.class,
            HttpMessageNotReadableException.class
    })
    ResponseEntity<ApiError> handleValidation(Exception ex) {
        String message = switch (ex) {
            case MethodArgumentNotValidException manv -> manv.getBindingResult().getFieldErrors().stream()
                    .map(error -> error.getField() + ": " + error.getDefaultMessage())
                    .collect(Collectors.joining("; "));
            case ConstraintViolationException cve -> cve.getConstraintViolations().stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining("; "));
            case MissingServletRequestParameterException msrp ->
                    "Missing required parameter '" + msrp.getParameterName() + "'";
            default -> "Malformed request payload";
        };
        if (message.isBlank()) {
            message = "Validation failed";
        }
        return buildError(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException ex) {
        if (hasSqlState(ex, PG_EXCLUSION_VIOLATION_SQL_STATE)) {
            return buildError(HttpStatus.CONFLICT, "RESERVATION_CONFLICT",
                    "Selected time slot overlaps an existing active reservation for this charger.");
        }
        return buildError(HttpStatus.CONFLICT, "DATA_INTEGRITY_VIOLATION",
                "Operation violates a database constraint.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected internal error occurred.");
    }

    private ResponseEntity<ApiError> buildError(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ApiError(code, message, clock.instant()));
    }

    private boolean hasSqlState(Throwable throwable, String targetSqlState) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SQLException sqlEx
                    && targetSqlState.equals(sqlEx.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
