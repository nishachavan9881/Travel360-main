package com.example.authservice.controller;

import com.example.authservice.dto.request.LoginRequest;
import com.example.authservice.dto.request.RegisterRequest;
import com.example.authservice.dto.response.AuthResponse;
import com.example.authservice.dto.response.UserResponse;
import com.example.authservice.security.CustomUserDetailsService;
import com.example.authservice.security.JwtAuthenticationFilter;
import com.example.authservice.security.JwtUtil;
import com.example.authservice.security.SecurityConfig;
import com.example.authservice.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class AuthControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private final JwtUtil tokens = new JwtUtil(SECRET, 3_600_000L);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private AuthService authService;
    @MockBean private CustomUserDetailsService userDetailsService; // required by SecurityConfig

    @Test
    void register_valid_returns201AndToken() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setName("Alice"); req.setEmail("alice@demo.com");
        req.setPassword("pw"); req.setRole("TRAVELER");
        when(authService.register(any())).thenReturn(
                new AuthResponse("tok", "alice@demo.com", "TRAVELER", 1L, "Alice", "123"));

        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("tok"))
                .andExpect(jsonPath("$.role").value("TRAVELER"));
    }

    @Test
    void register_invalidEmailAndBlankName_isRejected() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setName(""); req.setEmail("not-an-email");
        req.setPassword("pw"); req.setRole("TRAVELER");

        // No handler for MethodArgumentNotValidException exists, so @Valid failures fall through
        // to handleGeneral(Exception) -> HTTP 500 (documented current behavior).
        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isInternalServerError());
    }

    @Test
    void login_valid_returns200() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setEmail("alice@demo.com"); req.setPassword("pw");
        when(authService.login(any())).thenReturn(
                new AuthResponse("tok", "alice@demo.com", "TRAVELER", 1L, "Alice", "123"));

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@demo.com"));
    }

    @Test
    void me_withValidToken_returns200() throws Exception {
        UserResponse ur = new UserResponse();
        ur.setEmail("alice@demo.com"); ur.setRole("TRAVELER");
        when(authService.getCurrentUser("alice@demo.com")).thenReturn(ur);
        String token = tokens.generateToken("alice@demo.com", "TRAVELER", null);

        mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@demo.com"));
    }

    @Test
    void managers_isPublic_returns200() throws Exception {
        when(authService.listManagers(anyString())).thenReturn(List.of());

        mvc.perform(get("/api/v1/auth/managers").param("companyName", "Acme"))
                .andExpect(status().isOk());
    }
}
