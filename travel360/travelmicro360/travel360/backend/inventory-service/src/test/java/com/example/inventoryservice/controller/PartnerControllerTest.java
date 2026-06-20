package com.example.inventoryservice.controller;

import com.example.inventoryservice.dto.request.PartnerRequest;
import com.example.inventoryservice.dto.response.PartnerResponse;
import com.example.inventoryservice.security.JwtAuthenticationFilter;
import com.example.inventoryservice.security.JwtUtil;
import com.example.inventoryservice.security.SecurityConfig;
import com.example.inventoryservice.service.PartnerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller + security-rule test for PartnerController. Exercises the real JWT filter and the
 * @PreAuthorize("hasRole('ADMIN')") rule on POST /api/v1/partners:
 * ADMIN -> 201, wrong role -> 403, no token -> 403 (no AuthenticationEntryPoint configured),
 * and @Valid validation failure -> 500 (no MethodArgumentNotValidException handler).
 */
@WebMvcTest(PartnerController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class PartnerControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private PartnerService service;

    private static String token(String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder().subject(email).claim("role", role)
                .issuedAt(now).expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(key).compact();
    }

    private String validBody() throws Exception {
        PartnerRequest r = new PartnerRequest();
        r.setName("Hilton");
        r.setType("HOTEL");
        r.setStatus("ACTIVE");
        return json.writeValueAsString(r);
    }

    @Test
    void create_asAdmin_returns201() throws Exception {
        PartnerResponse resp = new PartnerResponse();
        resp.setPartnerId(1L);
        resp.setName("Hilton");
        when(service.create(any())).thenReturn(resp);

        mvc.perform(post("/api/v1/partners")
                        .header("Authorization", "Bearer " + token("admin@demo.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.partnerId").value(1));
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        mvc.perform(post("/api/v1/partners")
                        .header("Authorization", "Bearer " + token("traveler@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        // No AuthenticationEntryPoint is configured, so Spring Security answers unauthenticated
        // requests to protected endpoints with 403 (not 401). Asserting actual behavior.
        mvc.perform(post("/api/v1/partners")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        // @Valid failure: blank name (@NotBlank). GlobalExceptionHandler has no generic handler,
        // so MethodArgumentNotValidException is handled by Spring's default resolver -> 400.
        PartnerRequest r = new PartnerRequest();
        r.setType("HOTEL");
        // name left null -> @NotBlank violation
        mvc.perform(post("/api/v1/partners")
                        .header("Authorization", "Bearer " + token("admin@demo.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(r)))
                .andExpect(status().isBadRequest());
    }
}
