package com.banking.dto;

import com.banking.model.Transaction;
import com.banking.model.Transaction.TransactionStatus;
import com.banking.model.Transaction.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Safe transaction view returned by Customer and Admin history APIs.
 * Exposes only masked card numbers and never leaks sensitive hashes or raw card numbers.
 */
public class TransactionRecordResponse {

    private Long id;
    private String maskedCardNumber;
    private TransactionType type;
    private BigDecimal amount;
    private TransactionStatus status;
    private String reason;
    private LocalDateTime timestamp;

    public TransactionRecordResponse() {
    }

    public TransactionRecordResponse(
            Long id,
            String maskedCardNumber,
            TransactionType type,
            BigDecimal amount,
            TransactionStatus status,
            String reason,
            LocalDateTime timestamp) {
        this.id = id;
        this.maskedCardNumber = maskedCardNumber;
        this.type = type;
        this.amount = amount;
        this.status = status;
        this.reason = reason;
        this.timestamp = timestamp;
    }

    public static TransactionRecordResponse from(Transaction transaction) {
        String masked = transaction.getMaskedCardNumber();
        if (masked == null && transaction.getCard() != null) {
            masked = transaction.getCard().getMaskedCardNumber();
        }
        return new TransactionRecordResponse(
                transaction.getId(),
                masked,
                transaction.getType(),
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getReason(),
                transaction.getTimestamp());
    }

    public Long getId() {
        return id;
    }

    public String getMaskedCardNumber() {
        return maskedCardNumber;
    }

    public TransactionType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }
}
