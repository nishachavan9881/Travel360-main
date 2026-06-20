package com.example.authservice.mapper;

import com.example.authservice.dto.response.CompanyResponse;
import com.example.authservice.entity.Company;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Mapper test: Company entity -> CompanyResponse. */
class CompanyMapperTest {

    @Test
    void toResponse_mapsAllFields() {
        Company c = new Company();
        c.setCompanyId(5L);
        c.setName("Acme");
        c.setAddress("1 Main St");
        c.setContactEmail("contact@acme.com");
        c.setContactPhone("555");
        LocalDateTime now = LocalDateTime.now();
        c.setCreatedAt(now);

        CompanyResponse r = CompanyMapper.toResponse(c);

        assertEquals(5L, r.getCompanyId());
        assertEquals("Acme", r.getName());
        assertEquals("1 Main St", r.getAddress());
        assertEquals("contact@acme.com", r.getContactEmail());
        assertEquals("555", r.getContactPhone());
        assertEquals(now, r.getCreatedAt());
    }
}
