package com.banking.customer.dto;

import java.math.BigDecimal;

/**
 * Request payload for POST /customer/topup.
 * Card and customer identity are resolved solely from the authenticated JWT.
 */
public class TopUpRequest {

    private BigDecimal amount;

    public TopUpRequest() {
    }

    public TopUpRequest(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
