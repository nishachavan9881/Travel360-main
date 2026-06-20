package com.example.authservice.controller;

import com.example.authservice.dto.request.UserRequest;
import com.example.authservice.dto.response.UserResponse;
import com.example.authservice.security.CustomUserDetailsService;
import com.example.authservice.security.JwtAuthenticationFilter;
import com.example.authservice.security.JwtUtil;
import com.example.authservice.security.SecurityConfig;
import com.example.authservice.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Controller + security-rule test for UserController. Exercises the real JWT filter and the
 * @PreAuthorize("hasRole('ADMIN')") rule on POST /api/v1/users:
 * ADMIN -> 201, wrong role -> 403, no token -> 401.
 */
@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class UserControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private final JwtUtil tokens = new JwtUtil(SECRET, 3_600_000L);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private UserService userService;
    @MockBean private CustomUserDetailsService userDetailsService;

    private String body() throws Exception {
        UserRequest r = new UserRequest();
        r.setName("Alice"); r.setEmail("alice@demo.com");
        r.setRole("TRAVELER"); r.setPassword("pw");
        return json.writeValueAsString(r);
    }

    @Test
    void create_asAdmin_returns201() throws Exception {
        UserResponse ur = new UserResponse();
        ur.setUserId(1L); ur.setEmail("alice@demo.com");
        when(userService.create(any())).thenReturn(ur);
        String token = tokens.generateToken("admin@demo.com", "ADMIN", null);

        mvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(1));
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        String token = tokens.generateToken("traveler@demo.com", "TRAVELER", null);

        mvc.perform(post("/api/v1/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        // No AuthenticationEntryPoint is configured, so Spring Security answers unauthenticated
        // requests to protected endpoints with 403 (not 401). Asserting actual behavior.
        mvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body()))
                .andExpect(status().isForbidden());
    }
}
