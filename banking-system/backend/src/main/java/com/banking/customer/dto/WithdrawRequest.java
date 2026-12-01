package com.banking.customer.dto;

import java.math.BigDecimal;

/**
 * Request payload for POST /customer/withdraw.
 * Customer identity is resolved from the authenticated JWT; cardNumber and pin are entered per transaction.
 */
public class WithdrawRequest {

    private String cardNumber;
    private BigDecimal amount;
    private String pin;

    public WithdrawRequest() {
    }

    public WithdrawRequest(String cardNumber, BigDecimal amount, String pin) {
        this.cardNumber = cardNumber;
        this.amount = amount;
        this.pin = pin;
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

    public String getPin() {
        return pin;
    }

    public void setPin(String pin) {
        this.pin = pin;
    }
}
