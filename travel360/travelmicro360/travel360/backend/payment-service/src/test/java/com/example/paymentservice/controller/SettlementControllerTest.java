package com.example.paymentservice.controller;

import com.example.paymentservice.TestJwt;
import com.example.paymentservice.dto.request.SettlementRequest;
import com.example.paymentservice.dto.response.SettlementResponse;
import com.example.paymentservice.security.JwtAuthenticationFilter;
import com.example.paymentservice.security.JwtUtil;
import com.example.paymentservice.security.SecurityConfig;
import com.example.paymentservice.service.SettlementService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** SettlementController is class-level FINANCE_OFFICER/ADMIN: finance -> 2xx, wrong role -> 403, no token -> 403, @Valid -> 400. */
@WebMvcTest(SettlementController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class SettlementControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private SettlementService service;

    private String validBody() throws Exception {
        SettlementRequest r = new SettlementRequest();
        r.setPartnerId(1L); r.setAmount(new BigDecimal("90.00"));
        return json.writeValueAsString(r);
    }

    private SettlementResponse sample() {
        SettlementResponse r = new SettlementResponse();
        r.setSettlementId(1L); r.setStatus("PENDING");
        return r;
    }

    @Test
    void create_asFinance_returns201() throws Exception {
        when(service.create(any())).thenReturn(sample());
        mvc.perform(post("/api/v1/settlements")
                        .header("Authorization", "Bearer " + TestJwt.token("f@demo.com", "FINANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isCreated());
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        mvc.perform(post("/api/v1/settlements")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        mvc.perform(post("/api/v1/settlements")
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        mvc.perform(post("/api/v1/settlements")
                        .header("Authorization", "Bearer " + TestJwt.token("f@demo.com", "FINANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void complete_asFinance_returns200() throws Exception {
        when(service.complete(anyLong())).thenReturn(sample());
        mvc.perform(put("/api/v1/settlements/1/complete")
                        .header("Authorization", "Bearer " + TestJwt.token("f@demo.com", "FINANCE_OFFICER")))
                .andExpect(status().isOk());
    }
}
