package com.example.complianceservice.service;

import com.example.complianceservice.dto.request.ComplianceReportRequest;
import com.example.complianceservice.dto.response.ComplianceReportResponse;
import com.example.complianceservice.entity.ComplianceReport;
import com.example.complianceservice.exception.ResourceNotFoundException;
import com.example.complianceservice.repository.ComplianceReportRepository;
import com.example.complianceservice.service.impl.ComplianceReportServiceImpl;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComplianceReportServiceTest {

    @Mock private ComplianceReportRepository repo;
    @InjectMocks private ComplianceReportServiceImpl service;

    private ComplianceReportRequest req() {
        ComplianceReportRequest r = new ComplianceReportRequest();
        r.setTitle("Q1 Compliance");
        r.setDescription("quarterly review");
        r.setReportDate(LocalDate.of(2026, 3, 31));
        r.setCreatedByUserId(11L);
        r.setScope("FINANCE");
        r.setMetrics("{\"x\":1}");
        return r;
    }

    @Test
    void create_defaultsStatusToDraft_andMapsFields() {
        ComplianceReportRequest r = req();
        when(repo.save(any(ComplianceReport.class))).thenAnswer(inv -> {
            ComplianceReport c = inv.getArgument(0);
            c.setReportId(1L);
            return c;
        });

        ComplianceReportResponse res = service.create(r);

        ArgumentCaptor<ComplianceReport> captor = ArgumentCaptor.forClass(ComplianceReport.class);
        verify(repo).save(captor.capture());
        ComplianceReport saved = captor.getValue();
        assertEquals(ComplianceReport.Status.DRAFT, saved.getStatus());
        assertEquals("Q1 Compliance", saved.getTitle());
        assertEquals("quarterly review", saved.getDescription());
        assertEquals(LocalDate.of(2026, 3, 31), saved.getReportDate());
        assertEquals(11L, saved.getCreatedByUserId());
        assertEquals("FINANCE", saved.getScope());
        assertEquals("{\"x\":1}", saved.getMetrics());
        assertNotNull(saved.getGeneratedDate(), "generatedDate is stamped on create");

        // response mapping: Status enum -> String name
        assertEquals(1L, res.getReportId());
        assertEquals("DRAFT", res.getStatus());
        assertEquals("Q1 Compliance", res.getTitle());
        assertEquals("FINANCE", res.getScope());
    }

    @Test
    void create_withBlankTitle_derivesTitleFromScope() {
        ComplianceReportRequest r = req();
        r.setTitle("   ");
        r.setScope("SECURITY");
        when(repo.save(any(ComplianceReport.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(r);

        ArgumentCaptor<ComplianceReport> captor = ArgumentCaptor.forClass(ComplianceReport.class);
        verify(repo).save(captor.capture());
        String title = captor.getValue().getTitle();
        assertTrue(title.startsWith("SECURITY Report - "), "derived title was: " + title);
    }

    @Test
    void create_withBlankTitleAndBlankScope_usesAdHocPrefix() {
        ComplianceReportRequest r = req();
        r.setTitle(null);
        r.setScope("  ");
        when(repo.save(any(ComplianceReport.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(r);

        ArgumentCaptor<ComplianceReport> captor = ArgumentCaptor.forClass(ComplianceReport.class);
        verify(repo).save(captor.capture());
        assertTrue(captor.getValue().getTitle().startsWith("AD_HOC Report - "));
    }

    @Test
    void create_withNullReportDate_defaultsToToday() {
        ComplianceReportRequest r = req();
        r.setReportDate(null);
        when(repo.save(any(ComplianceReport.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(r);

        ArgumentCaptor<ComplianceReport> captor = ArgumentCaptor.forClass(ComplianceReport.class);
        verify(repo).save(captor.capture());
        assertEquals(LocalDate.now(), captor.getValue().getReportDate());
    }

    @Test
    void getById_found_mapsAllFields() {
        ComplianceReport c = new ComplianceReport();
        c.setReportId(8L);
        c.setTitle("Annual");
        c.setDescription("desc");
        c.setStatus(ComplianceReport.Status.APPROVED);
        c.setReportDate(LocalDate.of(2026, 1, 2));
        c.setCreatedByUserId(3L);
        c.setScope("ALL");
        c.setMetrics("{}");
        c.setGeneratedDate(LocalDate.of(2026, 1, 3));
        c.setCreatedAt(LocalDateTime.of(2026, 1, 3, 9, 0));
        when(repo.findById(8L)).thenReturn(Optional.of(c));

        ComplianceReportResponse res = service.getById(8L);

        assertEquals(8L, res.getReportId());
        assertEquals("Annual", res.getTitle());
        assertEquals("desc", res.getDescription());
        assertEquals("APPROVED", res.getStatus());
        assertEquals(LocalDate.of(2026, 1, 2), res.getReportDate());
        assertEquals(3L, res.getCreatedByUserId());
        assertEquals("ALL", res.getScope());
        assertEquals("{}", res.getMetrics());
        assertEquals(LocalDate.of(2026, 1, 3), res.getGeneratedDate());
        assertEquals(LocalDateTime.of(2026, 1, 3, 9, 0), res.getCreatedAt());
    }

    @Test
    void getById_notFound_throwsResourceNotFound() {
        when(repo.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(404L));
    }

    @Test
    void getAll_mapsPageContent() {
        ComplianceReport c = new ComplianceReport();
        c.setReportId(1L);
        c.setStatus(ComplianceReport.Status.SUBMITTED);
        c.setTitle("R");
        Pageable pageable = PageRequest.of(0, 5);
        when(repo.findAll(pageable)).thenReturn(new PageImpl<>(List.of(c), pageable, 1));

        Page<ComplianceReportResponse> page = service.getAll(pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals("SUBMITTED", page.getContent().get(0).getStatus());
    }

    @Test
    void delete_whenMissing_throws_andDoesNotDelete() {
        when(repo.existsById(9L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> service.delete(9L));
        verify(repo, never()).deleteById(any());
    }

    @Test
    void delete_whenPresent_deletes() {
        when(repo.existsById(9L)).thenReturn(true);
        service.delete(9L);
        verify(repo).deleteById(9L);
    }
}
