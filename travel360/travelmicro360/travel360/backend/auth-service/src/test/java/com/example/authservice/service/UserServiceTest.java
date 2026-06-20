package com.example.authservice.service;

import com.example.authservice.dto.request.UserRequest;
import com.example.authservice.dto.response.UserResponse;
import com.example.authservice.entity.Company;
import com.example.authservice.entity.User;
import com.example.authservice.exception.ResourceNotFoundException;
import com.example.authservice.repository.CompanyRepository;
import com.example.authservice.repository.UserRepository;
import com.example.authservice.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepo;
    @Mock private CompanyRepository companyRepo;
    @Mock private org.springframework.security.crypto.password.PasswordEncoder encoder;

    @InjectMocks private UserServiceImpl service;

    private UserRequest req(String role) {
        UserRequest r = new UserRequest();
        r.setName("Alice");
        r.setEmail("alice@demo.com");
        r.setPassword("secret");
        r.setRole(role);
        r.setPhone("123");
        r.setCompanyName("Acme");
        return r;
    }

    @Test
    void create_encodesPassword_andResolvesCompany() {
        UserRequest r = req("ADMIN");
        r.setCompanyId(9L);
        Company company = new Company();
        company.setCompanyId(9L);
        when(companyRepo.findById(9L)).thenReturn(Optional.of(company));
        when(encoder.encode("secret")).thenReturn("hashed");
        when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse resp = service.create(r);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(captor.capture());
        assertEquals("hashed", captor.getValue().getPassword());
        assertEquals(User.Role.ADMIN, captor.getValue().getRole());
        assertSame(company, captor.getValue().getCompany());
        assertEquals("alice@demo.com", resp.getEmail());
    }

    @Test
    void create_withNullPassword_doesNotEncode() {
        UserRequest r = req("TRAVELER");
        r.setPassword(null);
        when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(r);

        verify(encoder, never()).encode(any());
    }

    @Test
    void create_withInvalidRole_throwsIllegalArgument() {
        UserRequest r = req("NOT_A_ROLE");
        assertThrows(IllegalArgumentException.class, () -> service.create(r));
    }

    @Test
    void update_notFound_throws() {
        when(userRepo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(99L, req("ADMIN")));
    }

    @Test
    void update_blankPassword_keepsExistingPassword() {
        User existing = new User();
        existing.setUserId(1L);
        existing.setPassword("old-hash");
        existing.setRole(User.Role.TRAVELER);
        when(userRepo.findById(1L)).thenReturn(Optional.of(existing));
        when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        UserRequest r = req("ADMIN");
        r.setPassword("   ");

        service.update(1L, r);

        verify(encoder, never()).encode(any());
        assertEquals("old-hash", existing.getPassword());
        assertEquals(User.Role.ADMIN, existing.getRole());
    }

    @Test
    void getById_notFound_throws() {
        when(userRepo.findById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(7L));
    }

    @Test
    void delete_whenMissing_throws_andDoesNotDelete() {
        when(userRepo.existsById(3L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> service.delete(3L));
        verify(userRepo, never()).deleteById(any());
    }

    @Test
    void delete_whenPresent_deletes() {
        when(userRepo.existsById(3L)).thenReturn(true);
        service.delete(3L);
        verify(userRepo).deleteById(3L);
    }

    @Test
    void findByEmail_notFound_throws() {
        when(userRepo.findByEmail("ghost@demo.com")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.findByEmail("ghost@demo.com"));
    }

    @Test
    void findByRoleAndCompany_unknownRole_throwsNotFound() {
        assertThrows(ResourceNotFoundException.class,
                () -> service.findByRoleAndCompany("BOGUS", "Acme"));
    }

    @Test
    void findByRoleAndCompany_noMatch_throwsNotFound() {
        when(userRepo.findFirstByRoleAndCompanyName(User.Role.CORPORATE_MANAGER, "Acme"))
                .thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,
                () -> service.findByRoleAndCompany("CORPORATE_MANAGER", "Acme"));
    }

    @Test
    void findByRoleAndCompany_match_returnsResponse() {
        User m = new User();
        m.setUserId(10L);
        m.setRole(User.Role.CORPORATE_MANAGER);
        m.setEmail("mgr@acme.com");
        when(userRepo.findFirstByRoleAndCompanyName(User.Role.CORPORATE_MANAGER, "Acme"))
                .thenReturn(Optional.of(m));

        UserResponse resp = service.findByRoleAndCompany("CORPORATE_MANAGER", "Acme");

        assertEquals("mgr@acme.com", resp.getEmail());
    }
}
