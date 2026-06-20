package com.example.authservice.controller;

import com.example.authservice.dto.request.CompanyRequest;
import com.example.authservice.dto.response.CompanyResponse;
import com.example.authservice.security.CustomUserDetailsService;
import com.example.authservice.security.JwtAuthenticationFilter;
import com.example.authservice.security.JwtUtil;
import com.example.authservice.security.SecurityConfig;
import com.example.authservice.service.CompanyService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CompanyController: GET endpoints are public (permitAll via GET rule); POST requires ADMIN.
 */
@WebMvcTest(CompanyController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtUtil.class})
@TestPropertySource(properties = {
        "jwt.secret=test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789",
        "jwt.expiration-ms=3600000"
})
class CompanyControllerTest {

    private static final String SECRET = "test-secret-key-for-jwt-which-is-at-least-32-bytes-long-0123456789";
    private final JwtUtil tokens = new JwtUtil(SECRET, 3_600_000L);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @MockBean private CompanyService companyService;
    @MockBean private CustomUserDetailsService userDetailsService;

    @Test
    void list_isPublic_returns200() throws Exception {
        when(companyService.list()).thenReturn(List.of());
        mvc.perform(get("/api/v1/companies")).andExpect(status().isOk());
    }

    @Test
    void create_asAdmin_returns201() throws Exception {
        CompanyResponse cr = new CompanyResponse();
        cr.setCompanyId(1L); cr.setName("Acme");
        when(companyService.create(any())).thenReturn(cr);
        CompanyRequest req = new CompanyRequest(); req.setName("Acme");
        String token = tokens.generateToken("admin@demo.com", "ADMIN", null);

        mvc.perform(post("/api/v1/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Acme"));
    }

    @Test
    void create_asWrongRole_returns403() throws Exception {
        CompanyRequest req = new CompanyRequest(); req.setName("Acme");
        String token = tokens.generateToken("traveler@demo.com", "TRAVELER", null);

        mvc.perform(post("/api/v1/companies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_withNoToken_isForbidden() throws Exception {
        // No AuthenticationEntryPoint configured -> unauthenticated requests get 403, not 401.
        CompanyRequest req = new CompanyRequest(); req.setName("Acme");
        mvc.perform(post("/api/v1/companies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }
}
