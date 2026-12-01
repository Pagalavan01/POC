package com.banking.customer.dto;

import java.math.BigDecimal;

/**
 * Request payload for POST /customer/topup.
 * Customer identity is resolved from the authenticated JWT; cardNumber is entered per transaction.
 */
public class TopUpRequest {

    private String cardNumber;
    private BigDecimal amount;

    public TopUpRequest() {
    }

    public TopUpRequest(String cardNumber, BigDecimal amount) {
        this.cardNumber = cardNumber;
        this.amount = amount;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
