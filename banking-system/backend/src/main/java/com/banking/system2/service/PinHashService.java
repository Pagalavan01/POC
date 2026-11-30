package com.banking.system2.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

/**
 * Banking Core (System 2) service responsible for hashing and verifying
 * card PINs using SHA-256 via Java's built-in MessageDigest.
 */
@Service
public class PinHashService {

    private static final String HASH_ALGORITHM = "SHA-256";

    /**
     * Generates a SHA-256 hex-encoded hash for the given plaintext PIN.
     *
     * @param rawPin the plaintext PIN entered by the customer (never stored or logged)
     * @return 64-character lowercase hexadecimal SHA-256 hash
     */
    public String hashPin(String rawPin) {
        if (rawPin == null || rawPin.isBlank()) {
            throw new IllegalArgumentException("PIN must not be null or blank");
        }
        byte[] hashBytes = digestSha256(rawPin);
        // Convert raw 32-byte digest into a readable 64-character hex string for DB storage
        return HexFormat.of().formatHex(hashBytes);
    }

    /**
     * Verifies a plaintext PIN against a stored SHA-256 hex hash using
     * constant-time comparison via MessageDigest.isEqual().
     *
     * @param rawPin        the plaintext PIN entered by the customer
     * @param storedPinHash the SHA-256 hex hash stored in the database
     * @return true if the hashed PIN matches the stored hash, false otherwise
     */
    public boolean verifyPin(String rawPin, String storedPinHash) {
        if (rawPin == null || storedPinHash == null) {
            return false;
        }
        try {
            byte[] enteredHashBytes = digestSha256(rawPin);
            byte[] storedHashBytes = HexFormat.of().parseHex(storedPinHash);
            // Use constant-time comparison to prevent timing side-channel attacks
            return MessageDigest.isEqual(enteredHashBytes, storedHashBytes);
        } catch (IllegalArgumentException ex) {
            // Stored hash was not valid hex
            return false;
        }
    }

    /**
     * Computes the raw 32-byte SHA-256 digest of the input string in UTF-8.
     */
    private byte[] digestSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            return digest.digest(input.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
