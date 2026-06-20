package com.example.bookingservice;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Test-only helper that mints JWTs accepted by this service's JwtUtil/filter.
 * (The production JwtUtil here only parses tokens — it has no generateToken — so tests sign their own.)
 */
public final class TestJwt {
    public static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    private TestJwt() {}

    public static String token(String email, String role) {
        return token(email, role, null);
    }

    public static String token(String email, String role, String companyName) {
        Date now = new Date();
        var builder = Jwts.builder().subject(email).claim("role", role);
        if (companyName != null && !companyName.isBlank()) {
            builder = builder.claim("companyName", companyName);
        }
        return builder.issuedAt(now).expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(KEY).compact();
    }

    public static String expiredToken(String email, String role) {
        Date past = new Date(System.currentTimeMillis() - 10_000L);
        return Jwts.builder().subject(email).claim("role", role)
                .issuedAt(past).expiration(new Date(System.currentTimeMillis() - 1_000L))
                .signWith(KEY).compact();
    }

    public static String foreignToken(String email, String role) {
        SecretKey other = Keys.hmacShaKeyFor(
                "a-totally-different-secret-key-also-32-bytes-long-9876543210abcdef".getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder().subject(email).claim("role", role)
                .issuedAt(now).expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(other).compact();
    }
}
