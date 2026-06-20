package com.example.bookingservice.controller;

import com.example.bookingservice.TestJwt;
import com.example.bookingservice.dto.request.BookingRequest;
import com.example.bookingservice.dto.response.BookingResponse;
import com.example.bookingservice.security.JwtAuthenticationFilter;
import com.example.bookingservice.security.JwtUtil;
import com.example.bookingservice.security.SecurityConfig;
import com.example.bookingservice.service.BookingService;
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
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller + security-rule tests for BookingController. Exercises the real JWT filter and
 * @PreAuthorize role rules: create requires TRAVELER/TRAVEL_AGENT/ADMIN; approve requires
 * CORPORATE_MANAGER/ADMIN. No token -> 403; @Valid failure -> 400 (Spring default; this service's
 * GlobalExceptionHandler has no generic/validation handler).
 */
@WebMvcTest(BookingController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class BookingControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private BookingService service;

    private String validBody() throws Exception {
        BookingRequest r = new BookingRequest();
        r.setCustomerId(1L); r.setPartnerId(2L); r.setItemType("FLIGHT");
        r.setDate(LocalDate.now()); r.setAmount(new BigDecimal("100.00"));
        return json.writeValueAsString(r);
    }

    private BookingResponse sampleResponse() {
        BookingResponse resp = new BookingResponse();
        resp.setBookingId(1L);
        resp.setStatus("CONFIRMED");
        return resp;
    }

    @Test
    void create_asTraveler_returns201() throws Exception {
        when(service.create(any())).thenReturn(sampleResponse());
        mvc.perform(post("/api/v1/bookings")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        mvc.perform(post("/api/v1/bookings")
                        .header("Authorization", "Bearer " + TestJwt.token("f@demo.com", "FINANCE_OFFICER"))
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        mvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        // Empty body -> @NotNull fields fail. No generic handler => Spring default 400.
        mvc.perform(post("/api/v1/bookings")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void approve_asManager_returns200() throws Exception {
        when(service.approve(anyLong())).thenReturn(sampleResponse());
        mvc.perform(put("/api/v1/bookings/1/approve")
                        .header("Authorization", "Bearer " + TestJwt.token("m@demo.com", "CORPORATE_MANAGER")))
                .andExpect(status().isOk());
    }

    @Test
    void approve_asWrongRole_returns403() throws Exception {
        mvc.perform(put("/api/v1/bookings/1/approve")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void getById_authenticated_returns200() throws Exception {
        when(service.getById(1L)).thenReturn(sampleResponse());
        mvc.perform(get("/api/v1/bookings/1")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER")))
                .andExpect(status().isOk());
    }
}
