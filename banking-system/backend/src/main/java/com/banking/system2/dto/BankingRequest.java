package com.banking.system2.dto;

import java.math.BigDecimal;

/**
 * Request payload accepted by the Banking Core (System 2) /process endpoint.
 */
public class BankingRequest {

    private String cardNumber;
    private String pin;
    private BigDecimal amount;
    private String type;

    public BankingRequest() {
    }

    public BankingRequest(String cardNumber, String pin, BigDecimal amount, String type) {
        this.cardNumber = cardNumber;
        this.pin = pin;
        this.amount = amount;
        this.type = type;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public String getPin() {
        return pin;
    }

    public void setPin(String pin) {
        this.pin = pin;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }
}
