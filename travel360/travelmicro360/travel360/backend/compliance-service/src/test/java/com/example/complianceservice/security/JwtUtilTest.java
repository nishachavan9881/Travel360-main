package com.example.complianceservice.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Security tests for {@link JwtUtil}: claim extraction and validation of valid /
 * expired / malformed / wrong-signature tokens.
 *
 * <p>This service's {@code JwtUtil} does NOT generate tokens (no {@code generateToken});
 * it only parses/validates them. Tokens are therefore built directly with the jjwt
 * builder using the same signing secret.
 */
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private static final String OTHER_SECRET = "a-totally-different-secret-key-also-32-bytes-long-9876543210abcdef";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 3_600_000L);

    private static String token(String secret, String email, String role, long expirationMs) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key)
                .compact();
    }

    @Test
    void parse_roundTripsClaims() {
        String token = token(SECRET, "officer@demo.com", "COMPLIANCE_OFFICER", 3_600_000L);

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("officer@demo.com", jwtUtil.extractEmail(token));
        assertEquals("COMPLIANCE_OFFICER", jwtUtil.extractRole(token));
    }

    @Test
    void validate_expiredToken_returnsFalse() {
        String expired = token(SECRET, "officer@demo.com", "COMPLIANCE_OFFICER", -1_000L);

        assertFalse(jwtUtil.validateToken(expired));
    }

    @Test
    void validate_malformedToken_returnsFalse() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken("aaa.bbb.ccc"));
    }

    @Test
    void validate_wrongSignature_returnsFalse() {
        String foreignToken = token(OTHER_SECRET, "officer@demo.com", "COMPLIANCE_OFFICER", 3_600_000L);

        assertFalse(jwtUtil.validateToken(foreignToken));
    }

    @Test
    void extract_onTamperedToken_throws() {
        String token = token(SECRET, "officer@demo.com", "COMPLIANCE_OFFICER", 3_600_000L);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThrows(RuntimeException.class, () -> jwtUtil.extractEmail(tampered));
    }
}
