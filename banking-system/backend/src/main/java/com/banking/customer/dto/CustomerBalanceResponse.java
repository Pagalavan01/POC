package com.banking.customer.dto;

import java.math.BigDecimal;

/**
 * Response payload for GET /customer/balance.
 */
public class CustomerBalanceResponse {

    private BigDecimal balance;
    private String cardNumber;

    public CustomerBalanceResponse() {
    }

    public CustomerBalanceResponse(BigDecimal balance, String cardNumber) {
        this.balance = balance;
        this.cardNumber = cardNumber;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public String getCardNumber() {
        return cardNumber;
    }
}
