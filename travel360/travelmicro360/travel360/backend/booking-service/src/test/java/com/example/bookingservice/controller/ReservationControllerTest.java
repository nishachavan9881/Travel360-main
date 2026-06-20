package com.example.bookingservice.controller;

import com.example.bookingservice.TestJwt;
import com.example.bookingservice.dto.request.ReservationRequest;
import com.example.bookingservice.dto.response.ReservationResponse;
import com.example.bookingservice.security.JwtAuthenticationFilter;
import com.example.bookingservice.security.JwtUtil;
import com.example.bookingservice.security.SecurityConfig;
import com.example.bookingservice.service.ReservationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** ReservationController is class-level isAuthenticated(): valid token -> 2xx, no token -> 403, @Valid -> 400. */
@WebMvcTest(ReservationController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class ReservationControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private ReservationService service;

    @Test
    void create_authenticated_returns201() throws Exception {
        ReservationRequest req = new ReservationRequest();
        req.setBookingId(1L); req.setInventoryId(2L);
        req.setCheckIn(LocalDate.now()); req.setCheckOut(LocalDate.now().plusDays(1));
        ReservationResponse resp = new ReservationResponse();
        resp.setReservationId(1L);
        when(service.create(any())).thenReturn(resp);

        mvc.perform(post("/api/v1/reservations")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        ReservationRequest req = new ReservationRequest();
        req.setBookingId(1L); req.setInventoryId(2L);
        req.setCheckIn(LocalDate.now()); req.setCheckOut(LocalDate.now().plusDays(1));
        mvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        mvc.perform(post("/api/v1/reservations")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
