package com.example.paymentservice.service;

import com.example.paymentservice.dto.request.InvoiceRequest;
import com.example.paymentservice.dto.response.InvoiceResponse;
import com.example.paymentservice.entity.Invoice;
import com.example.paymentservice.exception.BadRequestException;
import com.example.paymentservice.exception.ResourceNotFoundException;
import com.example.paymentservice.client.ComplianceClient;
import com.example.paymentservice.repository.InvoiceRepository;
import com.example.paymentservice.service.PaymentService;
import com.example.paymentservice.service.impl.InvoiceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock private InvoiceRepository repo;
    @Mock private PaymentService paymentService;
    @Mock private ComplianceClient complianceClient;
    @InjectMocks private InvoiceServiceImpl invoiceService;

    private Invoice invoice;

    @BeforeEach
    void setUp() {
        invoice = new Invoice();
        invoice.setInvoiceId(7L);
        invoice.setBookingId(42L);
        invoice.setAmount(new BigDecimal("5500.00"));
        invoice.setStatus(Invoice.Status.SENT);
        invoice.setIssuedDate(LocalDate.now());
        invoice.setDueDate(LocalDate.now().plusDays(30));
    }

    @Test
    void testMarkPaid_Success() {
        when(repo.findById(7L)).thenReturn(Optional.of(invoice));
        when(repo.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponse result = invoiceService.markPaid(7L, null);

        assertEquals("PAID", result.getStatus());
        assertEquals(Invoice.Status.PAID, invoice.getStatus());
    }

    @Test
    void testMarkPaid_AlreadyPaid_Throws() {
        invoice.setStatus(Invoice.Status.PAID);
        when(repo.findById(7L)).thenReturn(Optional.of(invoice));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> invoiceService.markPaid(7L, null));
        assertTrue(ex.getMessage().toLowerCase().contains("already paid"));
        verify(repo, never()).save(any());
    }

    @Test
    void testMarkPaid_NotFound_Throws() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> invoiceService.markPaid(99L, null));
    }

    // --- added edge / orchestration coverage ---

    @Test
    void create_defaultsStatusSent_andDates() {
        InvoiceRequest req = new InvoiceRequest();
        req.setBookingId(42L);
        req.setAmount(new BigDecimal("100.00"));
        when(repo.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponse resp = invoiceService.create(req);

        assertEquals("SENT", resp.getStatus());
        assertNotNull(resp.getIssuedDate());
        assertNotNull(resp.getDueDate());
        assertEquals(42L, resp.getBookingId());
    }

    @Test
    void markPaid_createsPaymentAndAudits() {
        when(repo.findById(7L)).thenReturn(Optional.of(invoice));
        when(repo.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        invoiceService.markPaid(7L, "UPI");

        verify(paymentService, times(1)).create(any());
        verify(complianceClient, times(1)).logAudit(any());
    }

    @Test
    void markPaid_paymentCreateFails_stillMarksPaid() {
        when(repo.findById(7L)).thenReturn(Optional.of(invoice));
        when(repo.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("payment down")).when(paymentService).create(any());

        InvoiceResponse resp = invoiceService.markPaid(7L, "UPI");

        assertEquals("PAID", resp.getStatus()); // downstream failure must not roll back PAID
    }

    @Test
    void markPaid_onCancelledInvoice_throws() {
        invoice.setStatus(Invoice.Status.CANCELLED);
        when(repo.findById(7L)).thenReturn(Optional.of(invoice));
        assertThrows(BadRequestException.class, () -> invoiceService.markPaid(7L, null));
    }

    @Test
    void update_notFound_throws() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        InvoiceRequest req = new InvoiceRequest();
        req.setBookingId(1L); req.setAmount(new BigDecimal("1.00"));
        assertThrows(ResourceNotFoundException.class, () -> invoiceService.update(99L, req));
    }

    @Test
    void getById_notFound_throws() {
        when(repo.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> invoiceService.getById(99L));
    }

    @Test
    void cancelByBookingId_paidInvoice_isSkipped() {
        invoice.setStatus(Invoice.Status.PAID);
        when(repo.findByBookingId(42L)).thenReturn(Optional.of(invoice));

        invoiceService.cancelByBookingId(42L);

        assertEquals(Invoice.Status.PAID, invoice.getStatus());
        verify(repo, never()).save(any());
    }

    @Test
    void cancelByBookingId_sentInvoice_isCancelledAndAudited() {
        when(repo.findByBookingId(42L)).thenReturn(Optional.of(invoice));
        when(repo.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        invoiceService.cancelByBookingId(42L);

        assertEquals(Invoice.Status.CANCELLED, invoice.getStatus());
        verify(complianceClient, times(1)).logAudit(any());
    }
}
