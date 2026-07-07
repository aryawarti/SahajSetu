package com.sahajsetu.identity.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

/**
 * Creates and validates the JWTs that identify a citizen.
 *
 * The token subject is the citizen's UUID — every other service reads it from the token
 * to scope data access to that citizen only (tenant isolation starts here).
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final long expiryMinutes;

    public JwtService(@Value("${sahajsetu.jwt.secret}") String secret,
                      @Value("${sahajsetu.jwt.expiry-minutes}") long expiryMinutes) {
        // HMAC-SHA256 needs at least a 256-bit key; the configured secret provides it.
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiryMinutes = expiryMinutes;
    }

    public String generateToken(UUID citizenId, String email) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(citizenId.toString())
                .claim("email", email)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiryMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    /** Parses and validates the token; throws JwtException if invalid or expired. */
    public UUID extractCitizenId(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return UUID.fromString(claims.getSubject());
    }
}
