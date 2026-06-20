package com.example.bookingservice.client;

import com.example.bookingservice.client.dto.AuditLogCreateRequest;
import com.example.bookingservice.client.dto.CreateInvoiceRequest;
import com.example.bookingservice.client.dto.NotificationCreateRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Resilience4j fallback tests (category 6): when a downstream service is unavailable, Feign routes
 * to the fallback. Each fallback must degrade gracefully — return a null/default and never throw —
 * so the booking flow can continue.
 */
class FeignFallbackTest {

    @Test
    void inventoryFallback_returnsNull_andSwallowsVoidCalls() {
        InventoryClientFallback fb = new InventoryClientFallback();
        assertNull(fb.getById(1L));
        assertDoesNotThrow(() -> fb.decrement(1L));
        assertDoesNotThrow(() -> fb.increment(1L));
    }

    @Test
    void invoiceFallback_returnsNull_andSwallowsCancel() {
        InvoiceClientFallback fb = new InvoiceClientFallback();
        CreateInvoiceRequest req = new CreateInvoiceRequest(1L, new BigDecimal("100.00"), LocalDate.now(), LocalDate.now());
        assertNull(fb.createInvoice(req));
        assertNull(fb.settleInvoice(1L, "WALLET"));
        assertDoesNotThrow(() -> fb.cancelByBookingId(1L));
    }

    @Test
    void userFallback_returnsNullForAllLookups() {
        UserClientFallback fb = new UserClientFallback();
        assertNull(fb.findByRoleAndCompany("CORPORATE_MANAGER", "Acme"));
        assertNull(fb.getById(1L));
        assertNull(fb.getByEmail("a@b.com"));
    }

    @Test
    void notificationFallback_swallowsCall() {
        NotificationClientFallback fb = new NotificationClientFallback();
        NotificationCreateRequest req = new NotificationCreateRequest(1L, "BOOKING_CONFIRMED", "t", "m");
        assertDoesNotThrow(() -> fb.createNotification(req));
    }

    @Test
    void complianceFallback_swallowsAudit() {
        ComplianceClientFallback fb = new ComplianceClientFallback();
        AuditLogCreateRequest req = new AuditLogCreateRequest("CREATE", "Booking", 1L, "system", "details");
        assertDoesNotThrow(() -> fb.logAudit(req));
    }
}
