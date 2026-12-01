package com.banking.customer.dto;

import java.math.BigDecimal;

/**
 * Request payload for POST /customer/withdraw.
 * Customer and card identity are resolved solely from the authenticated JWT.
 */
public class WithdrawRequest {

    private BigDecimal amount;
    private String pin;

    public WithdrawRequest() {
    }

    public WithdrawRequest(BigDecimal amount, String pin) {
        this.amount = amount;
        this.pin = pin;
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
