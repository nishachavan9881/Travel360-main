package com.example.bookingservice.security;

import com.example.bookingservice.TestJwt;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Security tests for JwtUtil: claim extraction and validation of valid/expired/malformed/wrong-signature tokens. */
class JwtUtilTest {

    private final JwtUtil jwtUtil = new JwtUtil(TestJwt.SECRET, 3_600_000L);

    @Test
    void validToken_extractsClaims() {
        String token = TestJwt.token("alice@demo.com", "TRAVELER", "Acme");

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("alice@demo.com", jwtUtil.extractEmail(token));
        assertEquals("TRAVELER", jwtUtil.extractRole(token));
        assertEquals("Acme", jwtUtil.extractCompanyName(token));
    }

    @Test
    void tokenWithoutCompany_hasNullCompanyClaim() {
        String token = TestJwt.token("alice@demo.com", "TRAVELER");
        assertNull(jwtUtil.extractCompanyName(token));
    }

    @Test
    void expiredToken_isInvalid() {
        assertFalse(jwtUtil.validateToken(TestJwt.expiredToken("alice@demo.com", "TRAVELER")));
    }

    @Test
    void malformedToken_isInvalid() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken("aaa.bbb.ccc"));
    }

    @Test
    void wrongSignature_isInvalid() {
        assertFalse(jwtUtil.validateToken(TestJwt.foreignToken("alice@demo.com", "TRAVELER")));
    }
}
