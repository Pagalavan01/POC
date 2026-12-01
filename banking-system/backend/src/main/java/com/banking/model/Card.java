package com.banking.model;

import com.banking.security.CardEncryptionService;
import com.banking.security.CardNumberEncryptor;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Represents a payment card owned by a Customer.
 * Stores card numbers encrypted with AES-256-GCM, PINs hashed with SHA-256,
 * and masks card numbers when serialized.
 */
@Entity
@Table(name = "cards")
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore // Do not expose full card numbers in API responses
    @Convert(converter = CardNumberEncryptor.class)
    @Column(name = "card_number", nullable = false, length = 255)
    private String cardNumber;

    @JsonIgnore // Deterministic SHA-256 lookup hash so encrypted cards can still be queried
    @Column(name = "card_number_hash", nullable = false, unique = true, length = 64)
    private String cardNumberHash;

    @JsonIgnore // Never expose PIN hashes in API responses
    @Column(name = "pin_hash", nullable = false)
    private String pinHash;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    // A customer can own one or more cards
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    public Card() {
    }

    public Card(String cardNumber, String pinHash, BigDecimal balance, Customer customer) {
        this.cardNumber = cardNumber;
        this.cardNumberHash = CardEncryptionService.hashCardNumber(cardNumber);
        this.pinHash = pinHash;
        this.balance = balance;
        this.customer = customer;
    }

    @PrePersist
    @PreUpdate
    protected void syncCardNumberHash() {
        if (this.cardNumber != null) {
            this.cardNumberHash = CardEncryptionService.hashCardNumber(this.cardNumber);
        }
    }

    /**
     * Returns a masked representation of the card number (e.g., **** **** **** 1234)
     * for safe display in API responses.
     */
    public String getMaskedCardNumber() {
        return maskCardNumber(this.cardNumber);
    }

    /**
     * Masks a raw card number, keeping only the last 4 digits visible.
     */
    public static String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 4) {
            return "****";
        }
        String lastFour = cardNumber.substring(cardNumber.length() - 4);
        return "**** **** **** " + lastFour;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
        this.cardNumberHash = CardEncryptionService.hashCardNumber(cardNumber);
    }

    public String getCardNumberHash() {
        return cardNumberHash;
    }

    public String getPinHash() {
        return pinHash;
    }

    public void setPinHash(String pinHash) {
        this.pinHash = pinHash;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }
}
