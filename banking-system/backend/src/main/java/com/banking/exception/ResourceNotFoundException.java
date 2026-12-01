package com.banking.exception;

/**
 * Thrown when a requested domain resource (e.g., customer profile or card) does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    private final String errorCode;

    public ResourceNotFoundException(String message) {
        this(BankingErrorCodes.RESOURCE_NOT_FOUND, message);
    }

    public ResourceNotFoundException(String errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public String getErrorCode() {
        return errorCode;
    }
}
