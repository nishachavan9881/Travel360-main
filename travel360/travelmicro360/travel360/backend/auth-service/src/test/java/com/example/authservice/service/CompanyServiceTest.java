package com.example.authservice.service;

import com.example.authservice.dto.request.CompanyRequest;
import com.example.authservice.dto.response.CompanyResponse;
import com.example.authservice.entity.Company;
import com.example.authservice.exception.ResourceNotFoundException;
import com.example.authservice.repository.CompanyRepository;
import com.example.authservice.service.impl.CompanyServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock private CompanyRepository repo;
    @InjectMocks private CompanyServiceImpl service;

    @Test
    void list_mapsAll() {
        Company a = new Company(); a.setCompanyId(1L); a.setName("Acme");
        Company b = new Company(); b.setCompanyId(2L); b.setName("Globex");
        when(repo.findAll()).thenReturn(List.of(a, b));

        List<CompanyResponse> out = service.list();

        assertEquals(2, out.size());
        assertEquals("Acme", out.get(0).getName());
    }

    @Test
    void getById_found_returnsResponse() {
        Company c = new Company(); c.setCompanyId(5L); c.setName("Acme");
        when(repo.findById(5L)).thenReturn(Optional.of(c));

        assertEquals("Acme", service.getById(5L).getName());
    }

    @Test
    void getById_notFound_throws() {
        when(repo.findById(5L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(5L));
    }

    @Test
    void create_savesAndReturns() {
        CompanyRequest req = new CompanyRequest();
        req.setName("Acme");
        req.setAddress("1 Main");
        when(repo.save(any(Company.class))).thenAnswer(inv -> {
            Company c = inv.getArgument(0);
            c.setCompanyId(11L);
            return c;
        });

        CompanyResponse resp = service.create(req);

        assertEquals(11L, resp.getCompanyId());
        assertEquals("Acme", resp.getName());
    }

    @Test
    void update_notFound_throws() {
        when(repo.findById(8L)).thenReturn(Optional.empty());
        CompanyRequest req = new CompanyRequest();
        req.setName("X");
        assertThrows(ResourceNotFoundException.class, () -> service.update(8L, req));
    }

    @Test
    void update_found_updatesFields() {
        Company existing = new Company(); existing.setCompanyId(8L); existing.setName("Old");
        when(repo.findById(8L)).thenReturn(Optional.of(existing));
        when(repo.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        CompanyRequest req = new CompanyRequest();
        req.setName("New");
        req.setContactEmail("c@acme.com");

        CompanyResponse resp = service.update(8L, req);

        assertEquals("New", resp.getName());
        assertEquals("c@acme.com", resp.getContactEmail());
    }

    @Test
    void delete_delegatesToRepo() {
        service.delete(3L);
        verify(repo).deleteById(3L);
    }
}
