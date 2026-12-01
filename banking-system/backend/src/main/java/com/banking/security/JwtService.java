package com.banking.security;

import com.banking.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Generates and validates signed HS256 JWT tokens.
 * Reads the signing secret from the JWT_SECRET environment variable (jwt.secret).
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    // Ephemeral fallback key generated once per JVM only when JWT_SECRET is not provided,
    // ensuring no secret is ever hardcoded in source control.
    private static final SecretKey EPHEMERAL_JVM_KEY = Jwts.SIG.HS256.key().build();

    private final SecretKey signingKey;
    private final long expirationMs;

    public JwtService(
            @Value("${jwt.secret:}") String jwtSecret,
            @Value("${jwt.expiration-ms:3600000}") long expirationMs) {
        this.signingKey = initializeSigningKey(jwtSecret);
        this.expirationMs = expirationMs;
    }

    /**
     * Generates a signed JWT containing user ID, username, and role claims.
     */
    public String generateToken(User user) {
        return generateToken(user, expirationMs);
    }

    /**
     * Generates a signed JWT with an explicit lifetime in milliseconds.
     */
    public String generateToken(User user, long ttlMs) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + ttlMs);

        return Jwts.builder()
                .subject(user.getUsername())
                .claim("userId", user.getId())
                .claim("username", user.getUsername())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    /**
     * Parses and verifies the JWT signature and expiration.
     * Throws JwtException (e.g., ExpiredJwtException) if invalid or expired.
     */
    public Claims parseAndValidate(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUsername(Claims claims) {
        return claims.getSubject();
    }

    public String extractRole(Claims claims) {
        return claims.get("role", String.class);
    }

    public Long extractUserId(Claims claims) {
        Number userId = claims.get("userId", Number.class);
        return userId != null ? userId.longValue() : null;
    }

    private SecretKey initializeSigningKey(String jwtSecret) {
        if (jwtSecret != null && !jwtSecret.isBlank()) {
            byte[] keyBytes = jwtSecret.trim().getBytes(StandardCharsets.UTF_8);
            if (keyBytes.length < 32) {
                throw new IllegalArgumentException(
                        "JWT_SECRET must be at least 32 characters (256 bits) for HS256 signing");
            }
            return Keys.hmacShaKeyFor(keyBytes);
        }
        log.warn("JWT_SECRET environment variable is not set; using an ephemeral startup signing key.");
        return EPHEMERAL_JVM_KEY;
    }
}
