package com.banking.exception;

/**
 * Thrown when an incoming API request fails basic input validation
 * (e.g., missing fields, non-positive amount, or invalid transaction type).
 */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
