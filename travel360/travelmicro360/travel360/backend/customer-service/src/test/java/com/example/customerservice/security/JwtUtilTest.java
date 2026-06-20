package com.example.customerservice.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Security tests for {@link JwtUtil}: claim extraction and validation of
 * valid / expired / malformed / wrong-signature tokens.
 *
 * <p>Note: the customer-service {@code JwtUtil} does NOT expose a {@code generateToken}
 * method (unlike auth-service), so tokens are minted directly with the JJWT builder
 * using the same HMAC secret the util parses with.</p>
 */
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private static final String OTHER_SECRET = "a-totally-different-secret-key-also-32-bytes-long-9876543210abcdef";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 3_600_000L);

    /** Mint a signed token directly, mirroring how the gateway/auth service issues them. */
    private static String mint(String secret, String email, String role, long ttlMs) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMs))
                .signWith(key)
                .compact();
    }

    @Test
    void extract_roundTrips() {
        String token = mint(SECRET, "alice@demo.com", "ADMIN", 3_600_000L);

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("alice@demo.com", jwtUtil.extractEmail(token));
        assertEquals("ADMIN", jwtUtil.extractRole(token));
    }

    @Test
    void validate_expiredToken_returnsFalse() {
        // Negative TTL => token's expiration is in the past the moment it is created.
        String expired = mint(SECRET, "alice@demo.com", "ADMIN", -1_000L);

        assertFalse(jwtUtil.validateToken(expired));
    }

    @Test
    void validate_malformedToken_returnsFalse() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken("aaa.bbb.ccc"));
    }

    @Test
    void validate_wrongSignature_returnsFalse() {
        String foreignToken = mint(OTHER_SECRET, "alice@demo.com", "ADMIN", 3_600_000L);

        assertFalse(jwtUtil.validateToken(foreignToken));
    }

    @Test
    void extract_onTamperedToken_throws() {
        String token = mint(SECRET, "alice@demo.com", "ADMIN", 3_600_000L);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThrows(RuntimeException.class, () -> jwtUtil.extractEmail(tampered));
    }
}
