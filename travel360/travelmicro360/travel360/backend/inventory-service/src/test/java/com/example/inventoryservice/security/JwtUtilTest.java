package com.example.inventoryservice.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Security tests for {@link JwtUtil}: claim extraction and validation of valid / expired /
 * malformed / wrong-signature tokens. This service's JwtUtil has no generateToken helper, so
 * tokens are minted directly with the jjwt library using the same signing key.
 */
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private static final String OTHER_SECRET = "a-totally-different-secret-key-also-32-bytes-long-9876543210abcdef";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 3_600_000L);

    private static String token(String secret, String email, String role, long expiryMs) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder().subject(email).claim("role", role)
                .issuedAt(now).expiration(new Date(now.getTime() + expiryMs))
                .signWith(key).compact();
    }

    @Test
    void generateAndExtract_roundTrips() {
        String t = token(SECRET, "alice@demo.com", "ADMIN", 3_600_000L);

        assertTrue(jwtUtil.validateToken(t));
        assertEquals("alice@demo.com", jwtUtil.extractEmail(t));
        assertEquals("ADMIN", jwtUtil.extractRole(t));
    }

    @Test
    void validate_expiredToken_returnsFalse() {
        String expired = token(SECRET, "alice@demo.com", "ADMIN", -1_000L);

        assertFalse(jwtUtil.validateToken(expired));
    }

    @Test
    void validate_malformedToken_returnsFalse() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken("aaa.bbb.ccc"));
    }

    @Test
    void validate_wrongSignature_returnsFalse() {
        String foreignToken = token(OTHER_SECRET, "alice@demo.com", "ADMIN", 3_600_000L);

        assertFalse(jwtUtil.validateToken(foreignToken));
    }

    @Test
    void extract_onTamperedToken_throws() {
        String t = token(SECRET, "alice@demo.com", "ADMIN", 3_600_000L);
        String tampered = t.substring(0, t.length() - 2) + "xx";

        assertThrows(RuntimeException.class, () -> jwtUtil.extractEmail(tampered));
    }
}
