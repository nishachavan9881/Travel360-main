package com.example.customerservice.controller;

import com.example.customerservice.dto.request.CustomerRequest;
import com.example.customerservice.dto.response.CustomerResponse;
import com.example.customerservice.security.JwtAuthenticationFilter;
import com.example.customerservice.security.JwtUtil;
import com.example.customerservice.security.SecurityConfig;
import com.example.customerservice.service.CustomerService;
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
 * Controller + security-rule test for {@link CustomerController}. Exercises the real JWT filter
 * and the class-level {@code @PreAuthorize("hasAnyRole('TRAVEL_AGENT','ADMIN')")} rule on
 * POST /api/v1/customers:
 *   correct role -> 201, wrong role -> 403, no token -> 403, @Valid failure -> 500.
 *
 * <p>Tokens are minted directly with JJWT because the customer-service {@code JwtUtil}
 * has no {@code generateToken} method; the secret matches {@code @TestPropertySource}.</p>
 */
@WebMvcTest(CustomerController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class CustomerControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private CustomerService service;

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

    private String validBody() throws Exception {
        CustomerRequest r = new CustomerRequest();
        r.setName("Manu Gupta");
        r.setEmail("manu@example.com");
        r.setPhone("9876543210");
        r.setAddress("Bengaluru, IN");
        r.setUserId(101L);
        return json.writeValueAsString(r);
    }

    private String invalidBody() throws Exception {
        // Missing @NotBlank name and invalid @Email -> triggers @Valid failure.
        CustomerRequest r = new CustomerRequest();
        r.setName("");
        r.setEmail("not-an-email");
        return json.writeValueAsString(r);
    }

    @Test
    void create_asTravelAgent_returns201() throws Exception {
        CustomerResponse cr = new CustomerResponse();
        cr.setCustomerId(1L);
        cr.setName("Manu Gupta");
        when(service.create(any())).thenReturn(cr);

        mvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + token("agent@demo.com", "TRAVEL_AGENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(1));
    }

    @Test
    void create_asAdmin_returns201() throws Exception {
        CustomerResponse cr = new CustomerResponse();
        cr.setCustomerId(2L);
        when(service.create(any())).thenReturn(cr);

        mvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + token("admin@demo.com", "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").value(2));
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        mvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + token("traveler@demo.com", "TRAVELER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        // No AuthenticationEntryPoint is configured, so Spring Security answers unauthenticated
        // requests to protected endpoints with 403 (not 401). Asserting actual behavior.
        mvc.perform(post("/api/v1/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withInvalidBody_returns400() throws Exception {
        // GlobalExceptionHandler has no generic handler, so MethodArgumentNotValidException is
        // mapped by Spring's default resolver -> 400. Asserting actual behavior.
        mvc.perform(post("/api/v1/customers")
                        .header("Authorization", "Bearer " + token("agent@demo.com", "TRAVEL_AGENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody()))
                .andExpect(status().isBadRequest());
    }
}
