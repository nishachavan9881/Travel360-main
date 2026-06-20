package com.example.complianceservice.service;

import com.example.complianceservice.dto.request.KPIReportRequest;
import com.example.complianceservice.dto.response.KPIReportResponse;
import com.example.complianceservice.entity.KPIReport;
import com.example.complianceservice.exception.ResourceNotFoundException;
import com.example.complianceservice.repository.KPIReportRepository;
import com.example.complianceservice.service.impl.KPIReportServiceImpl;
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
class KPIReportServiceTest {

    @Mock private KPIReportRepository repo;
    @InjectMocks private KPIReportServiceImpl service;

    private KPIReportRequest req() {
        KPIReportRequest r = new KPIReportRequest();
        r.setMetricName("on_time_rate");
        r.setMetricValue(98.5);
        r.setReportDate(LocalDate.of(2026, 2, 1));
        r.setPeriod("MONTHLY");
        return r;
    }

    @Test
    void create_mapsAllFields() {
        KPIReportRequest r = req();
        when(repo.save(any(KPIReport.class))).thenAnswer(inv -> {
            KPIReport k = inv.getArgument(0);
            k.setKpiId(1L);
            return k;
        });

        KPIReportResponse res = service.create(r);

        ArgumentCaptor<KPIReport> captor = ArgumentCaptor.forClass(KPIReport.class);
        verify(repo).save(captor.capture());
        KPIReport saved = captor.getValue();
        assertEquals("on_time_rate", saved.getMetricName());
        assertEquals(98.5, saved.getMetricValue());
        assertEquals(LocalDate.of(2026, 2, 1), saved.getReportDate());
        assertEquals("MONTHLY", saved.getPeriod());

        assertEquals(1L, res.getKpiId());
        assertEquals("on_time_rate", res.getMetricName());
        assertEquals(98.5, res.getMetricValue());
        assertEquals(LocalDate.of(2026, 2, 1), res.getReportDate());
        assertEquals("MONTHLY", res.getPeriod());
    }

    @Test
    void create_withNullReportDate_defaultsToToday() {
        KPIReportRequest r = req();
        r.setReportDate(null);
        when(repo.save(any(KPIReport.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(r);

        ArgumentCaptor<KPIReport> captor = ArgumentCaptor.forClass(KPIReport.class);
        verify(repo).save(captor.capture());
        assertEquals(LocalDate.now(), captor.getValue().getReportDate());
    }

    @Test
    void getById_found_mapsEntityToResponse() {
        KPIReport k = new KPIReport();
        k.setKpiId(4L);
        k.setMetricName("cost_savings");
        k.setMetricValue(1200.0);
        k.setReportDate(LocalDate.of(2026, 1, 5));
        k.setPeriod("QUARTERLY");
        k.setCreatedAt(LocalDateTime.of(2026, 1, 5, 8, 30));
        when(repo.findById(4L)).thenReturn(Optional.of(k));

        KPIReportResponse res = service.getById(4L);

        assertEquals(4L, res.getKpiId());
        assertEquals("cost_savings", res.getMetricName());
        assertEquals(1200.0, res.getMetricValue());
        assertEquals(LocalDate.of(2026, 1, 5), res.getReportDate());
        assertEquals("QUARTERLY", res.getPeriod());
        assertEquals(LocalDateTime.of(2026, 1, 5, 8, 30), res.getCreatedAt());
    }

    @Test
    void getById_notFound_throwsResourceNotFound() {
        when(repo.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(404L));
    }

    @Test
    void getAll_mapsPageContent() {
        KPIReport k = new KPIReport();
        k.setKpiId(1L);
        k.setMetricName("usage");
        Pageable pageable = PageRequest.of(0, 20);
        when(repo.findAll(pageable)).thenReturn(new PageImpl<>(List.of(k), pageable, 1));

        Page<KPIReportResponse> page = service.getAll(pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals("usage", page.getContent().get(0).getMetricName());
    }

    @Test
    void delete_whenMissing_throws_andDoesNotDelete() {
        when(repo.existsById(2L)).thenReturn(false);
        assertThrows(ResourceNotFoundException.class, () -> service.delete(2L));
        verify(repo, never()).deleteById(any());
    }

    @Test
    void delete_whenPresent_deletes() {
        when(repo.existsById(2L)).thenReturn(true);
        service.delete(2L);
        verify(repo).deleteById(2L);
    }
}
