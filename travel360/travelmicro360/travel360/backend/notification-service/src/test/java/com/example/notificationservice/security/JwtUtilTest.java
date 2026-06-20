package com.example.notificationservice.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Security tests for {@link JwtUtil}: claim extraction and validation of valid / expired /
 * malformed / wrong-signature / tampered tokens. notification-service's JwtUtil exposes only
 * extractEmail / extractRole / validateToken (no generateToken), so tokens are minted here with
 * the jjwt builder directly.
 */
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private static final String OTHER_SECRET = "a-totally-different-secret-key-also-32-bytes-long-9876543210abcdef";

    private static final SecretKey KEY = key(SECRET);
    private static final SecretKey OTHER_KEY = key(OTHER_SECRET);

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 3_600_000L);

    private static SecretKey key(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    private static String mint(SecretKey signingKey, String email, String role, long ttlMs) {
        Date now = new Date();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMs))
                .signWith(signingKey)
                .compact();
    }

    @Test
    void validateAndExtract_roundTrips() {
        String token = mint(KEY, "alice@demo.com", "ADMIN", 3_600_000L);

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("alice@demo.com", jwtUtil.extractEmail(token));
        assertEquals("ADMIN", jwtUtil.extractRole(token));
    }

    @Test
    void validate_expiredToken_returnsFalse() {
        String expired = mint(KEY, "alice@demo.com", "ADMIN", -1_000L);

        assertFalse(jwtUtil.validateToken(expired));
    }

    @Test
    void validate_malformedToken_returnsFalse() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken("aaa.bbb.ccc"));
    }

    @Test
    void validate_wrongSignature_returnsFalse() {
        String foreignToken = mint(OTHER_KEY, "alice@demo.com", "ADMIN", 3_600_000L);

        assertFalse(jwtUtil.validateToken(foreignToken));
    }

    @Test
    void extract_onTamperedToken_throws() {
        String token = mint(KEY, "alice@demo.com", "ADMIN", 3_600_000L);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThrows(RuntimeException.class, () -> jwtUtil.extractEmail(tampered));
    }
}
