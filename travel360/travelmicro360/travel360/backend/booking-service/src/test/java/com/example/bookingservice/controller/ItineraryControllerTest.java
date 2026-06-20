package com.example.bookingservice.controller;

import com.example.bookingservice.TestJwt;
import com.example.bookingservice.dto.request.ItineraryRequest;
import com.example.bookingservice.dto.response.ItineraryResponse;
import com.example.bookingservice.security.JwtAuthenticationFilter;
import com.example.bookingservice.security.JwtUtil;
import com.example.bookingservice.security.SecurityConfig;
import com.example.bookingservice.service.ItineraryService;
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

/** ItineraryController is class-level isAuthenticated(): valid token -> 2xx, no token -> 403, @Valid -> 400. */
@WebMvcTest(ItineraryController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class ItineraryControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private ItineraryService service;

    @Test
    void create_authenticated_returns201() throws Exception {
        ItineraryRequest req = new ItineraryRequest();
        req.setCustomerId(1L); req.setTitle("Trip"); req.setStartDate(LocalDate.now());
        ItineraryResponse resp = new ItineraryResponse();
        resp.setItineraryId(1L);
        when(service.create(any())).thenReturn(resp);

        mvc.perform(post("/api/v1/itineraries")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        ItineraryRequest req = new ItineraryRequest();
        req.setCustomerId(1L); req.setTitle("Trip");
        mvc.perform(post("/api/v1/itineraries")
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        mvc.perform(post("/api/v1/itineraries")
                        .header("Authorization", "Bearer " + TestJwt.token("t@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
