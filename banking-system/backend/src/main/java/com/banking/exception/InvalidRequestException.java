package com.banking.exception;

/**
 * Thrown when an incoming API request fails basic input validation
 * (e.g., missing fields, non-positive amount, or invalid transaction type).
 */
public class InvalidRequestException extends RuntimeException {

    private final String errorCode;

    public InvalidRequestException(String message) {
        this(BankingErrorCodes.GATEWAY_VALIDATION_FAILED, message);
    }

    public InvalidRequestException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
