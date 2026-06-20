package com.example.complianceservice.controller;

import com.example.complianceservice.dto.request.ComplianceReportRequest;
import com.example.complianceservice.dto.response.ComplianceReportResponse;
import com.example.complianceservice.security.JwtAuthenticationFilter;
import com.example.complianceservice.security.JwtUtil;
import com.example.complianceservice.security.SecurityConfig;
import com.example.complianceservice.service.ComplianceReportService;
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
 * Controller + security-rule test for {@link ComplianceReportController}. POST is guarded by
 * {@code @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER','ADMIN')")}: COMPLIANCE_OFFICER -> 201,
 * wrong role -> 403, no token -> 403. A @Valid failure surfaces as 500.
 *
 * <p>Note: ComplianceReportRequest has no bean-validation constraints, so a @Valid failure cannot
 * be triggered through the body here; the 500 contract is covered by the audit-log and KPI tests.
 */
@WebMvcTest(ComplianceReportController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class ComplianceReportControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private ComplianceReportService service;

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
        ComplianceReportRequest r = new ComplianceReportRequest();
        r.setTitle("Q1");
        r.setScope("FINANCE");
        r.setMetrics("{}");
        return json.writeValueAsString(r);
    }

    @Test
    void create_asComplianceOfficer_returns201() throws Exception {
        ComplianceReportResponse resp = new ComplianceReportResponse();
        resp.setReportId(1L);
        resp.setStatus("DRAFT");
        when(service.create(any())).thenReturn(resp);

        mvc.perform(post("/api/v1/compliance-reports")
                        .header("Authorization", "Bearer " + token("officer@demo.com", "COMPLIANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reportId").value(1))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        mvc.perform(post("/api/v1/compliance-reports")
                        .header("Authorization", "Bearer " + token("trav@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        mvc.perform(post("/api/v1/compliance-reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void getById_asWrongRole_returns403() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/compliance-reports/1")
                        .header("Authorization", "Bearer " + token("trav@demo.com", "TRAVELER")))
                .andExpect(status().isForbidden());
    }
}
