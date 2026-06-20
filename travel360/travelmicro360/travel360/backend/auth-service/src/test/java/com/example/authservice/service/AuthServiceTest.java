package com.example.authservice.service;

import com.example.authservice.dto.request.LoginRequest;
import com.example.authservice.dto.request.RegisterRequest;
import com.example.authservice.dto.response.AuthResponse;
import com.example.authservice.entity.Company;
import com.example.authservice.entity.User;
import com.example.authservice.exception.BadRequestException;
import com.example.authservice.exception.ResourceNotFoundException;
import com.example.authservice.repository.CompanyRepository;
import com.example.authservice.repository.UserRepository;
import com.example.authservice.security.JwtUtil;
import com.example.authservice.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepo;
    @Mock private CompanyRepository companyRepo;
    @Mock private PasswordEncoder encoder;
    @Mock private JwtUtil jwtUtil;
    @Mock private AuthenticationManager authManager;

    @InjectMocks private AuthServiceImpl authService;

    private User demoUser;

    @BeforeEach
    void setUp() {
        demoUser = new User();
        demoUser.setUserId(1L);
        demoUser.setName("Demo Traveler");
        demoUser.setEmail("traveler@demo.com");
        demoUser.setRole(User.Role.TRAVELER);
        demoUser.setPassword("hashed");
    }

    @Test
    void testLogin_Success() {
        LoginRequest req = new LoginRequest();
        req.setEmail("traveler@demo.com");
        req.setPassword("demo123");

        when(authManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(null);
        when(userRepo.findByEmail("traveler@demo.com")).thenReturn(Optional.of(demoUser));
        when(jwtUtil.generateToken("traveler@demo.com", "TRAVELER", null)).thenReturn("jwt-token-abc");

        AuthResponse response = authService.login(req);

        assertNotNull(response);
        assertEquals("jwt-token-abc", response.getToken());
        assertEquals("traveler@demo.com", response.getEmail());
        assertEquals("TRAVELER", response.getRole());
        verify(authManager, times(1)).authenticate(any(UsernamePasswordAuthenticationToken.class));
    }

    @Test
    void testLogin_WrongPassword_Throws() {
        LoginRequest req = new LoginRequest();
        req.setEmail("traveler@demo.com");
        req.setPassword("wrong-password");

        when(authManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(BadCredentialsException.class, () -> authService.login(req));
        verify(userRepo, never()).findByEmail(anyString());
    }

    @Test
    void testLogin_UserNotFoundAfterAuth_Throws() {
        LoginRequest req = new LoginRequest();
        req.setEmail("ghost@demo.com");
        req.setPassword("demo123");

        when(authManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(null);
        when(userRepo.findByEmail("ghost@demo.com")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> authService.login(req));
    }

    // --- register ---

    private RegisterRequest registerReq() {
        RegisterRequest r = new RegisterRequest();
        r.setName("New User");
        r.setEmail("new@acme.com");
        r.setPassword("pw");
        r.setRole("TRAVELER");
        return r;
    }

    @Test
    void register_duplicateEmail_throwsBadRequest() {
        RegisterRequest r = registerReq();
        when(userRepo.existsByEmail("new@acme.com")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> authService.register(r));
        verify(userRepo, never()).save(any());
    }

    @Test
    void register_invalidRole_throwsIllegalArgument() {
        RegisterRequest r = registerReq();
        r.setRole("WIZARD");
        when(userRepo.existsByEmail(anyString())).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> authService.register(r));
    }

    @Test
    void register_withCompanyId_resolvesCompany_andEncodesPassword() {
        RegisterRequest r = registerReq();
        r.setCompanyId(3L);
        Company company = new Company();
        company.setCompanyId(3L);
        company.setName("Acme");
        when(userRepo.existsByEmail(anyString())).thenReturn(false);
        when(companyRepo.findById(3L)).thenReturn(Optional.of(company));
        when(encoder.encode("pw")).thenReturn("hashed-pw");
        when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtUtil.generateToken(eq("new@acme.com"), eq("TRAVELER"), eq("Acme"))).thenReturn("tok");

        AuthResponse resp = authService.register(r);

        assertEquals("tok", resp.getToken());
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(captor.capture());
        assertEquals("hashed-pw", captor.getValue().getPassword());
        assertEquals("Acme", captor.getValue().getCompanyName());
    }

    @Test
    void register_noCompanyId_assignsCompanyFromEmailDomain() {
        RegisterRequest r = registerReq(); // email new@acme.com
        Company byDomain = new Company();
        byDomain.setCompanyId(4L);
        byDomain.setName("AcmeByDomain");
        when(userRepo.existsByEmail(anyString())).thenReturn(false);
        when(companyRepo.findByDomain("acme.com")).thenReturn(Optional.of(byDomain));
        when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtUtil.generateToken(anyString(), anyString(), eq("AcmeByDomain"))).thenReturn("tok");

        AuthResponse resp = authService.register(r);

        assertEquals("tok", resp.getToken());
        verify(companyRepo).findByDomain("acme.com");
    }

    @Test
    void register_unknownDomain_fallsBackToIndependentCompany() {
        RegisterRequest r = registerReq();
        Company independent = new Company();
        independent.setCompanyId(99L);
        independent.setName("Independent");
        when(userRepo.existsByEmail(anyString())).thenReturn(false);
        when(companyRepo.findByDomain("acme.com")).thenReturn(Optional.empty());
        when(companyRepo.findByName("Independent")).thenReturn(Optional.of(independent));
        when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtUtil.generateToken(anyString(), anyString(), eq("Independent"))).thenReturn("tok");

        authService.register(r);

        verify(companyRepo).findByName("Independent");
    }

    // --- getCurrentUser / listManagers ---

    @Test
    void getCurrentUser_found_returnsResponse() {
        when(userRepo.findByEmail("traveler@demo.com")).thenReturn(Optional.of(demoUser));

        assertEquals("traveler@demo.com", authService.getCurrentUser("traveler@demo.com").getEmail());
    }

    @Test
    void getCurrentUser_notFound_throws() {
        when(userRepo.findByEmail("ghost@demo.com")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> authService.getCurrentUser("ghost@demo.com"));
    }

    @Test
    void listManagers_blankCompany_returnsEmpty_withoutHittingRepo() {
        assertTrue(authService.listManagers("  ").isEmpty());
        verify(userRepo, never()).findByRoleAndCompanyName(any(), anyString());
    }

    @Test
    void listManagers_returnsMappedManagers() {
        User mgr = new User();
        mgr.setUserId(2L);
        mgr.setName("Mgr");
        mgr.setEmail("mgr@acme.com");
        mgr.setRole(User.Role.CORPORATE_MANAGER);
        when(userRepo.findByRoleAndCompanyName(User.Role.CORPORATE_MANAGER, "Acme"))
                .thenReturn(java.util.List.of(mgr));

        assertEquals(1, authService.listManagers("Acme").size());
    }
}
