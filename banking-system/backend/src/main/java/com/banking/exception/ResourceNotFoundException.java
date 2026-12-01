package com.banking.exception;

/**
 * Thrown when a requested domain resource (e.g., customer profile or card) does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
