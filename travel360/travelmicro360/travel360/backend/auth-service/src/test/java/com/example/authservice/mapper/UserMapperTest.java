package com.example.authservice.mapper;

import com.example.authservice.dto.response.UserResponse;
import com.example.authservice.entity.Company;
import com.example.authservice.entity.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Mapper test: User entity -> UserResponse, including the company id and null-company branches. */
class UserMapperTest {

    @Test
    void toResponse_mapsAllFields_includingCompanyId() {
        Company company = new Company();
        company.setCompanyId(7L);
        company.setName("Acme");

        User u = new User();
        u.setUserId(1L);
        u.setName("Alice");
        u.setRole(User.Role.ADMIN);
        u.setEmail("alice@acme.com");
        u.setPhone("123");
        u.setCompanyName("Acme");
        u.setManagerEmail("mgr@acme.com");
        u.setCompany(company);
        LocalDateTime now = LocalDateTime.now();
        u.setCreatedAt(now);
        u.setUpdatedAt(now);

        UserResponse r = UserMapper.toResponse(u);

        assertEquals(1L, r.getUserId());
        assertEquals("Alice", r.getName());
        assertEquals("ADMIN", r.getRole());
        assertEquals("alice@acme.com", r.getEmail());
        assertEquals("123", r.getPhone());
        assertEquals("Acme", r.getCompanyName());
        assertEquals("mgr@acme.com", r.getManagerEmail());
        assertEquals(7L, r.getCompanyId());
        assertEquals(now, r.getCreatedAt());
        assertEquals(now, r.getUpdatedAt());
    }

    @Test
    void toResponse_withoutCompany_leavesCompanyIdNull() {
        User u = new User();
        u.setUserId(2L);
        u.setName("Bob");
        u.setRole(User.Role.TRAVELER);
        u.setEmail("bob@demo.com");

        UserResponse r = UserMapper.toResponse(u);

        assertEquals("TRAVELER", r.getRole());
        assertNull(r.getCompanyId());
    }
}
