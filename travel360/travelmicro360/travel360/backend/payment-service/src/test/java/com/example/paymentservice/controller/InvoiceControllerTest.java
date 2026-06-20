package com.example.paymentservice.controller;

import com.example.paymentservice.TestJwt;
import com.example.paymentservice.dto.request.InvoiceRequest;
import com.example.paymentservice.dto.response.InvoiceResponse;
import com.example.paymentservice.security.JwtAuthenticationFilter;
import com.example.paymentservice.security.JwtUtil;
import com.example.paymentservice.security.SecurityConfig;
import com.example.paymentservice.service.InvoiceService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * InvoiceController: POST create is isAuthenticated (loosened for booking-service Feign);
 * mark-paid requires FINANCE_OFFICER/ADMIN. No token -> 403; @Valid failure -> 400.
 */
@WebMvcTest(InvoiceController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class InvoiceControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private InvoiceService service;

    private String validBody() throws Exception {
        InvoiceRequest r = new InvoiceRequest();
        r.setBookingId(1L); r.setAmount(new BigDecimal("100.00"));
        return json.writeValueAsString(r);
    }

    private InvoiceResponse sample() {
        InvoiceResponse r = new InvoiceResponse();
        r.setInvoiceId(1L); r.setStatus("SENT");
        return r;
    }

    @Test
    void create_anyAuthenticated_returns201() throws Exception {
        when(service.create(any())).thenReturn(sample());
        // even a TRAVELER token is accepted because create is isAuthenticated()
        mvc.perform(post("/api/v1/invoices")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isCreated());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        mvc.perform(post("/api/v1/invoices")
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        mvc.perform(post("/api/v1/invoices")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void markPaid_asFinance_returns200() throws Exception {
        when(service.markPaid(eq(1L), any())).thenReturn(sample());
        mvc.perform(put("/api/v1/invoices/1/mark-paid")
                        .header("Authorization", "Bearer " + TestJwt.token("f@demo.com", "FINANCE_OFFICER")))
                .andExpect(status().isOk());
    }

    @Test
    void markPaid_asWrongRole_returns403() throws Exception {
        mvc.perform(put("/api/v1/invoices/1/mark-paid")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER")))
                .andExpect(status().isForbidden());
    }
}
