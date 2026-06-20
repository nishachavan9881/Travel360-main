package com.example.complianceservice.service;

import com.example.complianceservice.dto.request.AuditLogRequest;
import com.example.complianceservice.dto.response.AuditLogResponse;
import com.example.complianceservice.entity.AuditLog;
import com.example.complianceservice.exception.ResourceNotFoundException;
import com.example.complianceservice.repository.AuditLogRepository;
import com.example.complianceservice.service.impl.AuditLogServiceImpl;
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
class AuditLogServiceTest {

    @Mock private AuditLogRepository repo;
    @InjectMocks private AuditLogServiceImpl auditLogService;

    @Test
    void testLog_CreatesEntry() {
        AuditLogRequest req = new AuditLogRequest();
        req.setAction("CREATE");
        req.setEntityType("Booking");
        req.setEntityId(42L);
        req.setPerformedBy("system");
        req.setDetails("Booking created");

        when(repo.save(any(AuditLog.class))).thenAnswer(inv -> {
            AuditLog a = inv.getArgument(0);
            a.setLogId(1L);
            return a;
        });

        AuditLogResponse response = auditLogService.create(req);

        assertNotNull(response);
        assertEquals(1L, response.getLogId());
        assertEquals("CREATE", response.getAction());
        assertEquals("Booking", response.getEntityType());
        assertEquals(42L, response.getEntityId());
        assertNotNull(response.getTimestamp());
        verify(repo, times(1)).save(any(AuditLog.class));
    }

    @Test
    void create_setsTimestamp_andMapsAllFieldsToEntity() {
        AuditLogRequest req = new AuditLogRequest();
        req.setAction("DELETE");
        req.setEntityType("User");
        req.setEntityId(7L);
        req.setPerformedBy("admin@demo.com");
        req.setDetails("removed user");
        when(repo.save(any(AuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

        auditLogService.create(req);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repo).save(captor.capture());
        AuditLog saved = captor.getValue();
        assertEquals("DELETE", saved.getAction());
        assertEquals("User", saved.getEntityType());
        assertEquals(7L, saved.getEntityId());
        assertEquals("admin@demo.com", saved.getPerformedBy());
        assertEquals("removed user", saved.getDetails());
        assertNotNull(saved.getTimestamp(), "service must stamp the timestamp on create");
    }

    @Test
    void getById_found_mapsEntityToResponse() {
        AuditLog a = new AuditLog();
        a.setLogId(5L);
        a.setAction("UPDATE");
        a.setEntityType("Booking");
        a.setEntityId(99L);
        a.setPerformedBy("system");
        a.setDetails("changed status");
        a.setTimestamp(LocalDateTime.of(2026, 1, 1, 10, 0));
        when(repo.findById(5L)).thenReturn(Optional.of(a));

        AuditLogResponse res = auditLogService.getById(5L);

        assertEquals(5L, res.getLogId());
        assertEquals("UPDATE", res.getAction());
        assertEquals("Booking", res.getEntityType());
        assertEquals(99L, res.getEntityId());
        assertEquals("system", res.getPerformedBy());
        assertEquals("changed status", res.getDetails());
        assertEquals(LocalDateTime.of(2026, 1, 1, 10, 0), res.getTimestamp());
    }

    @Test
    void getById_notFound_throwsResourceNotFound() {
        when(repo.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> auditLogService.getById(404L));
    }

    @Test
    void getAll_mapsPageContent() {
        AuditLog a = new AuditLog();
        a.setLogId(1L);
        a.setAction("CREATE");
        Pageable pageable = PageRequest.of(0, 10);
        when(repo.findAll(pageable)).thenReturn(new PageImpl<>(List.of(a), pageable, 1));

        Page<AuditLogResponse> page = auditLogService.getAll(pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals("CREATE", page.getContent().get(0).getAction());
    }

    @Test
    void delete_whenMissing_throws_andDoesNotDelete() {
        when(repo.existsById(3L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> auditLogService.delete(3L));
        verify(repo, never()).deleteById(any());
    }

    @Test
    void delete_whenPresent_deletes() {
        when(repo.existsById(3L)).thenReturn(true);
        auditLogService.delete(3L);
        verify(repo).deleteById(3L);
    }
}
