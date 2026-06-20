package com.example.inventoryservice.service;

import com.example.inventoryservice.dto.request.PartnerRequest;
import com.example.inventoryservice.dto.response.PartnerResponse;
import com.example.inventoryservice.entity.Partner;
import com.example.inventoryservice.exception.ResourceNotFoundException;
import com.example.inventoryservice.repository.PartnerRepository;
import com.example.inventoryservice.service.impl.PartnerServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PartnerServiceTest {

    @Mock private PartnerRepository repo;

    @InjectMocks private PartnerServiceImpl service;

    private PartnerRequest req() {
        PartnerRequest r = new PartnerRequest();
        r.setName("Hilton");
        r.setType("HOTEL");
        r.setStatus("ACTIVE");
        return r;
    }

    private Partner entity(long id, String name, Partner.Type type, Partner.Status status) {
        Partner p = new Partner();
        p.setPartnerId(id);
        p.setName(name);
        p.setType(type);
        p.setStatus(status);
        p.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        return p;
    }

    @Test
    void create_mapsAllDtoFields() {
        when(repo.save(any(Partner.class))).thenAnswer(inv -> {
            Partner p = inv.getArgument(0);
            p.setPartnerId(11L);
            p.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
            return p;
        });

        PartnerResponse resp = service.create(req());

        ArgumentCaptor<Partner> captor = ArgumentCaptor.forClass(Partner.class);
        verify(repo).save(captor.capture());
        assertEquals(Partner.Type.HOTEL, captor.getValue().getType());
        assertEquals(Partner.Status.ACTIVE, captor.getValue().getStatus());

        assertEquals(11L, resp.getPartnerId());
        assertEquals("Hilton", resp.getName());
        assertEquals("HOTEL", resp.getType());
        assertEquals("ACTIVE", resp.getStatus());
        assertEquals(LocalDateTime.of(2026, 1, 1, 10, 0), resp.getCreatedAt());
    }

    @Test
    void create_withNullStatus_defaultsToActive() {
        PartnerRequest r = req();
        r.setStatus(null);
        when(repo.save(any(Partner.class))).thenAnswer(inv -> inv.getArgument(0));

        PartnerResponse resp = service.create(r);

        assertEquals("ACTIVE", resp.getStatus());
    }

    @Test
    void create_withInvalidType_throwsIllegalArgument() {
        PartnerRequest r = req();
        r.setType("SPACESHIP");
        assertThrows(IllegalArgumentException.class, () -> service.create(r));
    }

    @Test
    void create_withInvalidStatus_throwsIllegalArgument() {
        PartnerRequest r = req();
        r.setStatus("NOT_A_STATUS");
        assertThrows(IllegalArgumentException.class, () -> service.create(r));
    }

    @Test
    void update_notFound_throws() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(99L, req()));
    }

    @Test
    void update_changesFields() {
        Partner existing = entity(5L, "Hilton", Partner.Type.HOTEL, Partner.Status.ACTIVE);
        PartnerRequest r = req();
        r.setName("Marriott");
        r.setType("AIRLINE");
        r.setStatus("SUSPENDED");
        when(repo.findById(5L)).thenReturn(Optional.of(existing));
        when(repo.save(any(Partner.class))).thenAnswer(inv -> inv.getArgument(0));

        PartnerResponse resp = service.update(5L, r);

        assertEquals("Marriott", resp.getName());
        assertEquals("AIRLINE", resp.getType());
        assertEquals("SUSPENDED", resp.getStatus());
    }

    @Test
    void update_withNullTypeAndStatus_keepsExisting() {
        Partner existing = entity(5L, "Hilton", Partner.Type.HOTEL, Partner.Status.ACTIVE);
        PartnerRequest r = req();
        r.setName("Renamed");
        r.setType(null);
        r.setStatus(null);
        when(repo.findById(5L)).thenReturn(Optional.of(existing));
        when(repo.save(any(Partner.class))).thenAnswer(inv -> inv.getArgument(0));

        PartnerResponse resp = service.update(5L, r);

        assertEquals("Renamed", resp.getName());
        assertEquals("HOTEL", resp.getType());
        assertEquals("ACTIVE", resp.getStatus());
    }

    @Test
    void getById_notFound_throws() {
        when(repo.findById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(7L));
    }

    @Test
    void getById_found_mapsAllFields() {
        Partner p = entity(7L, "Hilton", Partner.Type.HOTEL, Partner.Status.ACTIVE);
        when(repo.findById(7L)).thenReturn(Optional.of(p));

        PartnerResponse resp = service.getById(7L);

        assertEquals(7L, resp.getPartnerId());
        assertEquals("Hilton", resp.getName());
        assertEquals("HOTEL", resp.getType());
        assertEquals("ACTIVE", resp.getStatus());
        assertEquals(LocalDateTime.of(2026, 1, 1, 10, 0), resp.getCreatedAt());
    }

    @Test
    void getAll_mapsPageContents() {
        Partner p = entity(7L, "Hilton", Partner.Type.HOTEL, Partner.Status.ACTIVE);
        Pageable pageable = PageRequest.of(0, 10);
        when(repo.findAll(pageable)).thenReturn(new PageImpl<>(List.of(p), pageable, 1));

        Page<PartnerResponse> page = service.getAll(pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals("Hilton", page.getContent().get(0).getName());
        assertEquals("HOTEL", page.getContent().get(0).getType());
    }

    @Test
    void delete_delegatesToRepository() {
        service.delete(5L);
        verify(repo).deleteById(5L);
    }
}
