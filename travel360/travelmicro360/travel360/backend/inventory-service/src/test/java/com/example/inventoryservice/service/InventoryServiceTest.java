package com.example.inventoryservice.service;

import com.example.inventoryservice.dto.request.InventoryRequest;
import com.example.inventoryservice.dto.response.InventoryResponse;
import com.example.inventoryservice.entity.Inventory;
import com.example.inventoryservice.entity.Partner;
import com.example.inventoryservice.exception.BadRequestException;
import com.example.inventoryservice.exception.ResourceNotFoundException;
import com.example.inventoryservice.repository.InventoryRepository;
import com.example.inventoryservice.repository.PartnerRepository;
import com.example.inventoryservice.service.impl.InventoryServiceImpl;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock private InventoryRepository repo;
    @Mock private PartnerRepository partnerRepo;

    @InjectMocks private InventoryServiceImpl service;

    private Partner partner(long id, String name) {
        Partner p = new Partner();
        p.setPartnerId(id);
        p.setName(name);
        p.setType(Partner.Type.HOTEL);
        p.setStatus(Partner.Status.ACTIVE);
        return p;
    }

    private InventoryRequest req() {
        InventoryRequest r = new InventoryRequest();
        r.setPartnerId(1L);
        r.setItemType("ROOM");
        r.setName("Deluxe Suite");
        r.setPrice(new BigDecimal("199.99"));
        r.setAvailability(5);
        r.setStatus("AVAILABLE");
        r.setDetails("Sea view");
        return r;
    }

    private Inventory entity(long id, Partner p, int availability, Inventory.Status status) {
        Inventory i = new Inventory();
        i.setInventoryId(id);
        i.setPartner(p);
        i.setItemType("ROOM");
        i.setName("Deluxe Suite");
        i.setPrice(new BigDecimal("199.99"));
        i.setAvailability(availability);
        i.setStatus(status);
        i.setDetails("Sea view");
        i.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        return i;
    }

    @Test
    void create_resolvesPartner_andMapsAllDtoFields() {
        Partner p = partner(1L, "Hilton");
        when(partnerRepo.findById(1L)).thenReturn(Optional.of(p));
        when(repo.save(any(Inventory.class))).thenAnswer(inv -> {
            Inventory i = inv.getArgument(0);
            i.setInventoryId(42L);
            i.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
            return i;
        });

        InventoryResponse resp = service.create(req());

        ArgumentCaptor<Inventory> captor = ArgumentCaptor.forClass(Inventory.class);
        verify(repo).save(captor.capture());
        assertSame(p, captor.getValue().getPartner());
        assertEquals(Inventory.Status.AVAILABLE, captor.getValue().getStatus());

        assertEquals(42L, resp.getInventoryId());
        assertEquals(1L, resp.getPartnerId());
        assertEquals("Hilton", resp.getPartnerName());
        assertEquals("ROOM", resp.getItemType());
        assertEquals("Deluxe Suite", resp.getName());
        assertEquals(new BigDecimal("199.99"), resp.getPrice());
        assertEquals(5, resp.getAvailability());
        assertEquals("AVAILABLE", resp.getStatus());
        assertEquals("Sea view", resp.getDetails());
        assertEquals(LocalDateTime.of(2026, 1, 1, 10, 0), resp.getCreatedAt());
    }

    @Test
    void create_withNullStatus_defaultsToAvailable() {
        Partner p = partner(1L, "Hilton");
        InventoryRequest r = req();
        r.setStatus(null);
        when(partnerRepo.findById(1L)).thenReturn(Optional.of(p));
        when(repo.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse resp = service.create(r);

        assertEquals("AVAILABLE", resp.getStatus());
    }

    @Test
    void create_partnerNotFound_throws() {
        when(partnerRepo.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.create(req()));
        verify(repo, never()).save(any());
    }

    @Test
    void create_withInvalidStatus_throwsIllegalArgument() {
        Partner p = partner(1L, "Hilton");
        InventoryRequest r = req();
        r.setStatus("NOT_A_STATUS");
        when(partnerRepo.findById(1L)).thenReturn(Optional.of(p));
        assertThrows(IllegalArgumentException.class, () -> service.create(r));
    }

    @Test
    void update_notFound_throws() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(99L, req()));
    }

    @Test
    void update_changesPartnerAndFields() {
        Partner oldP = partner(1L, "Hilton");
        Partner newP = partner(2L, "Marriott");
        Inventory existing = entity(7L, oldP, 5, Inventory.Status.AVAILABLE);
        InventoryRequest r = req();
        r.setPartnerId(2L);
        r.setName("Renamed");
        r.setStatus("DISCONTINUED");
        when(repo.findById(7L)).thenReturn(Optional.of(existing));
        when(partnerRepo.findById(2L)).thenReturn(Optional.of(newP));
        when(repo.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse resp = service.update(7L, r);

        assertEquals(2L, resp.getPartnerId());
        assertEquals("Marriott", resp.getPartnerName());
        assertEquals("Renamed", resp.getName());
        assertEquals("DISCONTINUED", resp.getStatus());
    }

    @Test
    void update_partnerNotFound_throws() {
        Inventory existing = entity(7L, partner(1L, "Hilton"), 5, Inventory.Status.AVAILABLE);
        InventoryRequest r = req();
        r.setPartnerId(2L);
        when(repo.findById(7L)).thenReturn(Optional.of(existing));
        when(partnerRepo.findById(2L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(7L, r));
    }

    @Test
    void getById_notFound_throws() {
        when(repo.findById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(7L));
    }

    @Test
    void getById_found_mapsAllFields() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 3, Inventory.Status.AVAILABLE);
        when(repo.findById(7L)).thenReturn(Optional.of(i));

        InventoryResponse resp = service.getById(7L);

        assertEquals(7L, resp.getInventoryId());
        assertEquals(1L, resp.getPartnerId());
        assertEquals("Hilton", resp.getPartnerName());
        assertEquals("ROOM", resp.getItemType());
        assertEquals("Deluxe Suite", resp.getName());
        assertEquals(new BigDecimal("199.99"), resp.getPrice());
        assertEquals(3, resp.getAvailability());
        assertEquals("AVAILABLE", resp.getStatus());
        assertEquals("Sea view", resp.getDetails());
        assertEquals(LocalDateTime.of(2026, 1, 1, 10, 0), resp.getCreatedAt());
    }

    @Test
    void getAll_mapsPageContents() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 3, Inventory.Status.AVAILABLE);
        Pageable pageable = PageRequest.of(0, 10);
        when(repo.findAll(pageable)).thenReturn(new PageImpl<>(List.of(i), pageable, 1));

        Page<InventoryResponse> page = service.getAll(pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals("Hilton", page.getContent().get(0).getPartnerName());
        assertEquals(7L, page.getContent().get(0).getInventoryId());
    }

    @Test
    void delete_delegatesToRepository() {
        service.delete(5L);
        verify(repo).deleteById(5L);
    }

    @Test
    void decrement_notFound_throws() {
        when(repo.findById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.decrement(7L));
    }

    @Test
    void decrement_whenZeroAvailability_throwsBadRequest() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 0, Inventory.Status.SOLD_OUT);
        when(repo.findById(7L)).thenReturn(Optional.of(i));
        assertThrows(BadRequestException.class, () -> service.decrement(7L));
        verify(repo, never()).save(any());
    }

    @Test
    void decrement_whenNullAvailability_throwsBadRequest() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 0, Inventory.Status.AVAILABLE);
        i.setAvailability(null);
        when(repo.findById(7L)).thenReturn(Optional.of(i));
        assertThrows(BadRequestException.class, () -> service.decrement(7L));
    }

    @Test
    void decrement_reducesAvailability() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 3, Inventory.Status.AVAILABLE);
        when(repo.findById(7L)).thenReturn(Optional.of(i));
        when(repo.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse resp = service.decrement(7L);

        assertEquals(2, resp.getAvailability());
        assertEquals("AVAILABLE", resp.getStatus());
    }

    @Test
    void decrement_toZero_marksSoldOut() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 1, Inventory.Status.AVAILABLE);
        when(repo.findById(7L)).thenReturn(Optional.of(i));
        when(repo.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse resp = service.decrement(7L);

        assertEquals(0, resp.getAvailability());
        assertEquals("SOLD_OUT", resp.getStatus());
    }

    @Test
    void increment_notFound_throws() {
        when(repo.findById(7L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.increment(7L));
    }

    @Test
    void increment_fromSoldOut_marksAvailable() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 0, Inventory.Status.SOLD_OUT);
        when(repo.findById(7L)).thenReturn(Optional.of(i));
        when(repo.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse resp = service.increment(7L);

        assertEquals(1, resp.getAvailability());
        assertEquals("AVAILABLE", resp.getStatus());
    }

    @Test
    void increment_withNullAvailability_treatsAsZero() {
        Inventory i = entity(7L, partner(1L, "Hilton"), 0, Inventory.Status.AVAILABLE);
        i.setAvailability(null);
        when(repo.findById(7L)).thenReturn(Optional.of(i));
        when(repo.save(any(Inventory.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryResponse resp = service.increment(7L);

        assertEquals(1, resp.getAvailability());
        assertEquals("AVAILABLE", resp.getStatus());
    }
}
