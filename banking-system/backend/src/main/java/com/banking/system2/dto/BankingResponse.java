package com.banking.system2.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/**
 * Unified response payload returned by System 2 and forwarded by System 1.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BankingResponse {

    private String status;
    private String errorCode;
    private String message;
    private Long transactionId;
    private BigDecimal amount;
    private BigDecimal balance;

    public BankingResponse() {
    }

    private BankingResponse(
            String status, String errorCode, String message, Long transactionId, BigDecimal amount, BigDecimal balance) {
        this.status = status;
        this.errorCode = errorCode;
        this.message = message;
        this.transactionId = transactionId;
        this.amount = amount;
        this.balance = balance;
    }

    public static BankingResponse success(String message, Long transactionId, BigDecimal amount, BigDecimal balance) {
        return new BankingResponse("SUCCESS", null, message, transactionId, amount, balance);
    }

    public static BankingResponse declined(String message) {
        return new BankingResponse("DECLINED", null, message, null, null, null);
    }

    public static BankingResponse declined(String errorCode, String message) {
        return new BankingResponse("DECLINED", errorCode, message, null, null, null);
    }

    public static BankingResponse error(String message) {
        return new BankingResponse("ERROR", null, message, null, null, null);
    }

    public static BankingResponse error(String errorCode, String message) {
        return new BankingResponse("ERROR", errorCode, message, null, null, null);
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public void setErrorCode(String errorCode) {
        this.errorCode = errorCode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(Long transactionId) {
        this.transactionId = transactionId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }
}
