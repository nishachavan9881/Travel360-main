package com.example.notificationservice.controller;

import com.example.notificationservice.dto.request.NotificationRequest;
import com.example.notificationservice.dto.response.NotificationResponse;
import com.example.notificationservice.security.JwtAuthenticationFilter;
import com.example.notificationservice.security.JwtUtil;
import com.example.notificationservice.security.SecurityConfig;
import com.example.notificationservice.service.NotificationService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller + security-rule test for {@link NotificationController}. Exercises the real JWT filter
 * and the class-level {@code @PreAuthorize("isAuthenticated()")} rule. All endpoints only require
 * authentication (no role restriction), so we assert:
 *  - valid token -> 2xx (201 for create, 200 for read/mark-read, 204 for delete),
 *  - no token on a protected endpoint -> 403 (NOT 401, no AuthenticationEntryPoint configured),
 *  - any authenticated role is accepted (TRAVELER and ADMIN both succeed),
 *  - @Valid failure on POST -> 500 (no MethodArgumentNotValidException handler is registered).
 */
@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class NotificationControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private NotificationService service;

    /** notification-service JwtUtil has no generateToken(), so build a signed token directly. */
    private String token(String email, String role) {
        Date now = new Date();
        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(KEY)
                .compact();
    }

    private String validBody() throws Exception {
        NotificationRequest r = new NotificationRequest();
        r.setUserId(1L);
        r.setType("BOOKING_CONFIRMED");
        r.setTitle("Booking Confirmed");
        r.setMessage("Your flight is booked.");
        return json.writeValueAsString(r);
    }

    private NotificationResponse sampleResponse() {
        NotificationResponse resp = new NotificationResponse();
        resp.setNotificationId(10L);
        resp.setUserId(1L);
        resp.setType("BOOKING_CONFIRMED");
        resp.setTitle("Booking Confirmed");
        resp.setIsRead(false);
        return resp;
    }

    @Test
    void create_withValidToken_returns201() throws Exception {
        when(service.create(any())).thenReturn(sampleResponse());

        mvc.perform(post("/api/v1/notifications")
                        .header("Authorization", "Bearer " + token("traveler@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(10))
                .andExpect(jsonPath("$.type").value("BOOKING_CONFIRMED"));
    }

    @Test
    void create_asAnyAuthenticatedRole_returns201() throws Exception {
        when(service.create(any())).thenReturn(sampleResponse());

        // No role restriction: an ADMIN token is also accepted.
        mvc.perform(post("/api/v1/notifications")
                        .header("Authorization", "Bearer " + token("admin@demo.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        // No AuthenticationEntryPoint configured -> unauthenticated request to a protected
        // endpoint is answered with 403 (not 401). Asserting actual behavior.
        mvc.perform(post("/api/v1/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        // userId/type/title are @NotNull/@NotBlank. The @Valid failure surfaces as
        // MethodArgumentNotValidException; with no generic handler, Spring's default resolver -> 400.
        NotificationRequest bad = new NotificationRequest(); // all required fields null/blank
        mvc.perform(post("/api/v1/notifications")
                        .header("Authorization", "Bearer " + token("traveler@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getById_withValidToken_returns200() throws Exception {
        when(service.getById(10L)).thenReturn(sampleResponse());

        mvc.perform(get("/api/v1/notifications/10")
                        .header("Authorization", "Bearer " + token("traveler@demo.com", "TRAVELER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationId").value(10));
    }

    @Test
    void getById_withNoToken_isForbidden() throws Exception {
        mvc.perform(get("/api/v1/notifications/10"))
                .andExpect(status().isForbidden());
    }

    @Test
    void markAsRead_withValidToken_returns200() throws Exception {
        NotificationResponse read = sampleResponse();
        read.setIsRead(true);
        when(service.markAsRead(10L)).thenReturn(read);

        mvc.perform(put("/api/v1/notifications/10/read")
                        .header("Authorization", "Bearer " + token("traveler@demo.com", "TRAVELER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isRead").value(true));
    }

    @Test
    void delete_withValidToken_returns204() throws Exception {
        mvc.perform(delete("/api/v1/notifications/10")
                        .header("Authorization", "Bearer " + token("traveler@demo.com", "TRAVELER")))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_withNoToken_isForbidden() throws Exception {
        mvc.perform(delete("/api/v1/notifications/10"))
                .andExpect(status().isForbidden());
    }
}
