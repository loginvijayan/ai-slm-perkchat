package com.perkchat.sentinel.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

/**
 * Stateless JWT provider.
 * Tokens encode: tenantId, userId, sessionId.
 * Clients obtain a token by exchanging their API key at POST /api/v1/auth/token.
 */
@Component
@Slf4j
public class JwtTokenProvider {

    private final SecretKey signingKey;
    private final long      expirationMs;
    private final String    issuer;

    public JwtTokenProvider(
            @Value("${sentinel.jwt.secret}")         String secret,
            @Value("${sentinel.jwt.expiration-ms}")  long   expirationMs,
            @Value("${sentinel.jwt.issuer}")         String issuer) {

        // Derive a 256-bit HMAC-SHA256 key from the configured secret
        this.signingKey   = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
        this.issuer       = issuer;
    }

    /**
     * Generates a signed JWT for an authenticated tenant user.
     *
     * @param tenantId  UUID of the tenant
     * @param userId    Identifier of the user (employee ID or email)
     * @param sessionId A stable session identifier (client-generated UUID)
     * @return Compact serialized JWT string
     */
    public String generateToken(UUID tenantId, String userId, String sessionId) {
        Date now    = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(userId)
                .issuer(issuer)
                .issuedAt(now)
                .expiration(expiry)
                .claim("tenantId",  tenantId.toString())
                .claim("sessionId", sessionId)
                .signWith(signingKey)
                .compact();
    }

    /**
     * Validates the token and returns the parsed Claims.
     *
     * @throws JwtException if the token is invalid, expired, or tampered.
     */
    public Claims validateAndExtract(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUserId(Claims claims)    { return claims.getSubject(); }
    public String extractTenantId(Claims claims)  { return claims.get("tenantId",  String.class); }
    public String extractSessionId(Claims claims) { return claims.get("sessionId", String.class); }

    /** Non-throwing validation — returns false on any error. */
    public boolean isValid(String token) {
        try {
            validateAndExtract(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT validation failed: {}", e.getMessage());
            return false;
        }
    }
}
