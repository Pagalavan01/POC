package com.banking.exception;

import com.banking.system2.dto.BankingResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Maps validation, authentication, authorization, and infrastructure errors to clean HTTP responses
 * with standardized error codes without leaking stack traces, database paths, or sensitive data.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<BankingResponse> handleInvalidRequest(InvalidRequestException ex) {
        log.warn("Request validation failed: code={}", ex.getErrorCode());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BankingResponse.error(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<BankingResponse> handleMalformedJson(HttpMessageNotReadableException ex) {
        log.warn("Malformed JSON request payload received");
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BankingResponse.error(
                        BankingErrorCodes.GATEWAY_VALIDATION_FAILED,
                        BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<BankingResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.warn("Invalid request parameter type for parameter={}", ex.getName());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(BankingResponse.error(
                        BankingErrorCodes.GATEWAY_VALIDATION_FAILED,
                        BankingErrorCodes.MSG_GATEWAY_VALIDATION_FAILED));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<BankingResponse> handleAuthenticationException(AuthenticationException ex) {
        log.warn("Authentication failed");
        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(BankingResponse.error(
                        BankingErrorCodes.INVALID_CREDENTIALS,
                        BankingErrorCodes.MSG_INVALID_CREDENTIALS));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<BankingResponse> handleAccessDenied(AccessDeniedException ex) {
        if (BankingErrorCodes.MSG_CARD_UNAUTHORIZED.equals(ex.getMessage())) {
            log.warn("Unauthorized card usage attempt blocked");
            return ResponseEntity
                    .status(HttpStatus.FORBIDDEN)
                    .body(BankingResponse.error(
                            BankingErrorCodes.CARD_UNAUTHORIZED,
                            BankingErrorCodes.MSG_CARD_UNAUTHORIZED));
        }
        log.warn("Access denied for authenticated principal");
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(BankingResponse.error(
                        BankingErrorCodes.ACCESS_DENIED,
                        BankingErrorCodes.MSG_ACCESS_DENIED));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<BankingResponse> handleNotFound(ResourceNotFoundException ex) {
        log.warn("Requested domain resource not found: code={}", ex.getErrorCode());
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(BankingResponse.error(ex.getErrorCode(), ex.getMessage()));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<BankingResponse> handleDatabaseError(DataAccessException ex) {
        log.error("Database infrastructure failure while processing request", ex);
        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(BankingResponse.error(
                        BankingErrorCodes.BANKING_PROCESSING_FAILURE,
                        BankingErrorCodes.MSG_BANKING_PROCESSING_FAILURE));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<BankingResponse> handleUnexpectedError(Exception ex) {
        log.error("Unexpected internal error while processing request", ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(BankingResponse.error(
                        BankingErrorCodes.INTERNAL_ERROR,
                        BankingErrorCodes.MSG_INTERNAL_ERROR));
    }
}
