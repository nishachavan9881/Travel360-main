package com.example.complianceservice.controller;

import com.example.complianceservice.dto.request.KPIReportRequest;
import com.example.complianceservice.dto.response.KPIReportResponse;
import com.example.complianceservice.security.JwtAuthenticationFilter;
import com.example.complianceservice.security.JwtUtil;
import com.example.complianceservice.security.SecurityConfig;
import com.example.complianceservice.service.KPIReportService;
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
 * Controller + security-rule test for {@link KPIReportController}. The whole controller is guarded
 * by {@code @PreAuthorize("hasAnyRole('COMPLIANCE_OFFICER','ADMIN','FINANCE_OFFICER')")}:
 * an allowed role -> 201, wrong role -> 403, no token -> 403. A @Valid failure surfaces as 500
 * (metricName is @NotBlank; with no MethodArgumentNotValidException handler the status is 500).
 */
@WebMvcTest(KPIReportController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class KPIReportControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private KPIReportService service;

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
        KPIReportRequest r = new KPIReportRequest();
        r.setMetricName("on_time_rate");
        r.setMetricValue(98.5);
        r.setPeriod("MONTHLY");
        return json.writeValueAsString(r);
    }

    @Test
    void create_asFinanceOfficer_returns201() throws Exception {
        KPIReportResponse resp = new KPIReportResponse();
        resp.setKpiId(1L);
        resp.setMetricName("on_time_rate");
        when(service.create(any())).thenReturn(resp);

        mvc.perform(post("/api/v1/kpi-reports")
                        .header("Authorization", "Bearer " + token("fin@demo.com", "FINANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kpiId").value(1));
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        mvc.perform(post("/api/v1/kpi-reports")
                        .header("Authorization", "Bearer " + token("trav@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        mvc.perform(post("/api/v1/kpi-reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withValidationFailure_returns400() throws Exception {
        // metricName is @NotBlank; blank value triggers @Valid failure. No generic handler exists,
        // so Spring's default resolver maps MethodArgumentNotValidException -> 400.
        KPIReportRequest r = new KPIReportRequest();
        r.setMetricName("   ");
        r.setPeriod("MONTHLY");
        mvc.perform(post("/api/v1/kpi-reports")
                        .header("Authorization", "Bearer " + token("fin@demo.com", "FINANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(r)))
                .andExpect(status().isBadRequest());
    }
}
