package com.example.paymentservice.security;

import com.example.paymentservice.TestJwt;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Security tests for JwtUtil: claim extraction and validation of valid/expired/malformed/wrong-signature tokens. */
class JwtUtilTest {

    private final JwtUtil jwtUtil = new JwtUtil(TestJwt.SECRET, 3_600_000L);

    @Test
    void validToken_extractsClaims() {
        String token = TestJwt.token("fin@demo.com", "FINANCE_OFFICER");
        assertTrue(jwtUtil.validateToken(token));
        assertEquals("fin@demo.com", jwtUtil.extractEmail(token));
        assertEquals("FINANCE_OFFICER", jwtUtil.extractRole(token));
    }

    @Test
    void expiredToken_isInvalid() {
        assertFalse(jwtUtil.validateToken(TestJwt.expiredToken("fin@demo.com", "FINANCE_OFFICER")));
    }

    @Test
    void malformedToken_isInvalid() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
        assertFalse(jwtUtil.validateToken("aaa.bbb.ccc"));
    }

    @Test
    void wrongSignature_isInvalid() {
        assertFalse(jwtUtil.validateToken(TestJwt.foreignToken("fin@demo.com", "FINANCE_OFFICER")));
    }
}
