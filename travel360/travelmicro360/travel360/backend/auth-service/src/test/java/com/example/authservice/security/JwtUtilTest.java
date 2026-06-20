package com.example.authservice.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Security tests for {@link JwtUtil}: token generation, claim extraction and validation
 * of valid / expired / malformed / wrong-signature tokens.
 */
class JwtUtilTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private static final String OTHER_SECRET = "a-totally-different-secret-key-also-32-bytes-long-9876543210abcdef";

    private final JwtUtil jwtUtil = new JwtUtil(SECRET, 3_600_000L);

    @Test
    void generateAndExtract_roundTrips() {
        String token = jwtUtil.generateToken("alice@demo.com", "ADMIN", "Acme");

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("alice@demo.com", jwtUtil.extractEmail(token));
        assertEquals("ADMIN", jwtUtil.extractRole(token));
        assertEquals("Acme", jwtUtil.extractCompanyName(token));
    }

    @Test
    void generate_withoutCompany_hasNoCompanyClaim() {
        String token = jwtUtil.generateToken("bob@demo.com", "TRAVELER", null);

        assertTrue(jwtUtil.validateToken(token));
        assertNull(jwtUtil.extractCompanyName(token));
    }

    @Test
    void generate_withBlankCompany_hasNoCompanyClaim() {
        String token = jwtUtil.generateToken("bob@demo.com", "TRAVELER", "   ");
        assertNull(jwtUtil.extractCompanyName(token));
    }

    @Test
    void validate_expiredToken_returnsFalse() {
        // Negative expiry => token's expiration is in the past the moment it is created.
        JwtUtil expiringUtil = new JwtUtil(SECRET, -1_000L);
        String expired = expiringUtil.generateToken("alice@demo.com", "ADMIN", null);

        assertFalse(jwtUtil.validateToken(expired));
    }

    @Test
    void validate_malformedToken_returnsFalse() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken("aaa.bbb.ccc"));
    }

    @Test
    void validate_wrongSignature_returnsFalse() {
        String foreignToken = new JwtUtil(OTHER_SECRET, 3_600_000L)
                .generateToken("alice@demo.com", "ADMIN", null);

        assertFalse(jwtUtil.validateToken(foreignToken));
    }

    @Test
    void extract_onTamperedToken_throws() {
        String token = jwtUtil.generateToken("alice@demo.com", "ADMIN", null);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThrows(RuntimeException.class, () -> jwtUtil.extractEmail(tampered));
    }
}
