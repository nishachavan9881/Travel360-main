package com.example.complianceservice.controller;

import com.example.complianceservice.dto.request.AuditLogRequest;
import com.example.complianceservice.dto.response.AuditLogResponse;
import com.example.complianceservice.security.JwtAuthenticationFilter;
import com.example.complianceservice.security.JwtUtil;
import com.example.complianceservice.security.SecurityConfig;
import com.example.complianceservice.service.AuditLogService;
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
 * Controller + security-rule test for {@link AuditLogController}. POST /api/v1/audit-logs is
 * guarded by {@code @PreAuthorize("isAuthenticated()")} (other services write logs on behalf of
 * the acting user), so any valid token -> 201 and no token -> 403 (no AuthenticationEntryPoint
 * is configured). A @Valid failure surfaces as 500 (no MethodArgumentNotValidException handler).
 */
@WebMvcTest(AuditLogController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class AuditLogControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private AuditLogService service;

    private static String token(String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(key)
                .compact();
    }

    private String body() throws Exception {
        AuditLogRequest r = new AuditLogRequest();
        r.setAction("CREATE");
        r.setEntityType("Booking");
        r.setEntityId(42L);
        r.setPerformedBy("system");
        r.setDetails("created");
        return json.writeValueAsString(r);
    }

    @Test
    void create_asAnyAuthenticatedUser_returns201() throws Exception {
        AuditLogResponse resp = new AuditLogResponse();
        resp.setLogId(1L);
        resp.setAction("CREATE");
        when(service.create(any())).thenReturn(resp);

        // A non-compliance role still passes isAuthenticated().
        mvc.perform(post("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + token("svc@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.logId").value(1));
    }

    @Test
    void create_withComplianceOfficer_returns201() throws Exception {
        AuditLogResponse resp = new AuditLogResponse();
        resp.setLogId(2L);
        when(service.create(any())).thenReturn(resp);

        mvc.perform(post("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + token("officer@demo.com", "COMPLIANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isCreated());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        mvc.perform(post("/api/v1/audit-logs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withValidationFailure_returns400() throws Exception {
        // action is @NotBlank; blank action triggers @Valid failure. With no generic handler,
        // Spring's default resolver maps MethodArgumentNotValidException -> 400.
        AuditLogRequest r = new AuditLogRequest();
        r.setAction("   ");
        mvc.perform(post("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + token("svc@demo.com", "COMPLIANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(r)))
                .andExpect(status().isBadRequest());
    }
}
