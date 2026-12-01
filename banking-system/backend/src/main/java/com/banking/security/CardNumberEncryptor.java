package com.banking.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.stereotype.Component;

/**
 * JPA AttributeConverter that transparently encrypts card numbers with AES-256-GCM
 * before persisting to the database and decrypts them when loading entities.
 */
@Component
@Converter
public class CardNumberEncryptor implements AttributeConverter<String, String> {

    private final CardEncryptionService cardEncryptionService;

    public CardNumberEncryptor(CardEncryptionService cardEncryptionService) {
        this.cardEncryptionService = cardEncryptionService;
    }

    @Override
    public String convertToDatabaseColumn(String plainCardNumber) {
        return cardEncryptionService.encrypt(plainCardNumber);
    }

    @Override
    public String convertToEntityAttribute(String encryptedCardNumber) {
        return cardEncryptionService.decrypt(encryptedCardNumber);
    }
}
