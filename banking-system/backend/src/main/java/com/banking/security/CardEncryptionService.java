package com.banking.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Provides AES-256-GCM authenticated encryption for card numbers stored at rest,
 * plus deterministic SHA-256 hashing for indexed database lookups.
 */
@Service
public class CardEncryptionService {

    private static final String AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int AES_KEY_SIZE_BITS = 256;
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;

    // Generated once per JVM when no external CARD_ENCRYPTION_KEY is provided,
    // avoiding hardcoded secrets in source control while keeping shared in-memory H2 contexts consistent.
    private static final SecretKey EPHEMERAL_JVM_KEY = generateRandomAesKey();

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public CardEncryptionService(
            @Value("${banking.security.card-encryption-key:}") String base64Key) {
        this.secretKey = initializeKey(base64Key);
    }

    /**
     * Encrypts a plaintext card number using AES-256-GCM with a fresh random 12-byte IV.
     * Output format: Base64(12-byte IV || ciphertext + 16-byte GCM tag).
     */
    public String encrypt(String plainCardNumber) {
        if (plainCardNumber == null) {
            return null;
        }
        try {
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainCardNumber.getBytes(StandardCharsets.UTF_8));

            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherBytes.length);
            buffer.put(iv);
            buffer.put(cipherBytes);
            return Base64.getEncoder().encodeToString(buffer.array());
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to encrypt card number", ex);
        }
    }

    /**
     * Decrypts a Base64-encoded AES-256-GCM ciphertext back into the plaintext card number.
     */
    public String decrypt(String encryptedCardNumber) {
        if (encryptedCardNumber == null) {
            return null;
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedCardNumber);
            if (decoded.length <= GCM_IV_LENGTH_BYTES) {
                throw new IllegalArgumentException("Invalid encrypted card number payload");
            }

            ByteBuffer buffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            buffer.get(iv);
            byte[] cipherBytes = new byte[buffer.remaining()];
            buffer.get(cipherBytes);

            Cipher cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] plainBytes = cipher.doFinal(cipherBytes);
            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to decrypt card number", ex);
        }
    }

    /**
     * Produces a deterministic SHA-256 hex digest of a card number for database lookups,
     * allowing random-IV AES-256-GCM encryption on the stored card number column.
     */
    public static String hashCardNumber(String cardNumber) {
        if (cardNumber == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(cardNumber.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    private SecretKey initializeKey(String base64Key) {
        if (base64Key != null && !base64Key.isBlank()) {
            byte[] keyBytes = Base64.getDecoder().decode(base64Key.trim());
            if (keyBytes.length != 32) {
                throw new IllegalArgumentException(
                        "banking.security.card-encryption-key must decode to 32 bytes (256 bits)");
            }
            return new SecretKeySpec(keyBytes, "AES");
        }
        return EPHEMERAL_JVM_KEY;
    }

    private static SecretKey generateRandomAesKey() {
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
            keyGenerator.init(AES_KEY_SIZE_BITS, new SecureRandom());
            return keyGenerator.generateKey();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("AES algorithm not available", ex);
        }
    }
}
