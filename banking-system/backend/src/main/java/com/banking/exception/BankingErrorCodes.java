package com.banking.exception;

/**
 * Centralized error codes and standardized banking messages shared across
 * System 1, System 2, customer self-service, security, and exception handling.
 */
public final class BankingErrorCodes {

    private BankingErrorCodes() {
    }

    // Error / Decline Codes
    public static final String INVALID_CARD_FORMAT = "INVALID_CARD_FORMAT";
    public static final String INVALID_CARD = "INVALID_CARD";
    public static final String CARD_NOT_SUPPORTED = "CARD_NOT_SUPPORTED";
    public static final String CARD_UNAUTHORIZED = "CARD_UNAUTHORIZED";
    public static final String INCORRECT_PIN = "INCORRECT_PIN";
    public static final String INSUFFICIENT_BALANCE = "INSUFFICIENT_BALANCE";
    public static final String INVALID_AMOUNT = "INVALID_AMOUNT";
    public static final String GATEWAY_VALIDATION_FAILED = "GATEWAY_VALIDATION_FAILED";
    public static final String BANKING_PROCESSING_FAILURE = "BANKING_PROCESSING_FAILURE";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";
    public static final String SESSION_EXPIRED = "SESSION_EXPIRED";
    public static final String AUTH_INVALID = "AUTH_INVALID";
    public static final String AUTH_REQUIRED = "AUTH_REQUIRED";
    public static final String INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String ACCESS_DENIED = "ACCESS_DENIED";
    public static final String RESOURCE_NOT_FOUND = "RESOURCE_NOT_FOUND";

    // Standardized Backend / Admin Reasons & Messages
    public static final String MSG_INVALID_CARD_FORMAT = "Please enter a valid 16-digit card number.";
    public static final String MSG_INVALID_CARD = "Invalid card number.";
    public static final String MSG_UNSUPPORTED_CARD = "Unsupported card.";
    public static final String MSG_CARD_UNAUTHORIZED = "Card not authorized for this account.";
    public static final String MSG_INCORRECT_PIN = "Incorrect card PIN.";
    public static final String MSG_INSUFFICIENT_BALANCE = "Insufficient balance.";
    public static final String MSG_INVALID_AMOUNT = "Invalid transaction amount.";
    public static final String MSG_GATEWAY_VALIDATION_FAILED = "Transaction gateway validation failed.";
    public static final String MSG_BANKING_PROCESSING_FAILURE = "Banking system processing failure.";
    public static final String MSG_INTERNAL_ERROR = "Internal processing error.";
    public static final String MSG_SESSION_EXPIRED = "Your session has expired. Please log in again.";
    public static final String MSG_INVALID_CREDENTIALS = "Invalid username or password.";
    public static final String MSG_ACCESS_DENIED = "Access denied: insufficient permissions.";
    public static final String MSG_TOPUP_SUCCESS = "Top-up completed successfully.";
    public static final String MSG_WITHDRAW_SUCCESS = "Withdrawal completed successfully.";
}
