package com.example.paymentservice.client;

import com.example.paymentservice.client.dto.AuditLogCreateRequest;
import com.example.paymentservice.client.dto.NotificationCreateRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Resilience4j fallback tests (category 6): each downstream fallback degrades gracefully —
 * returns a null/default and never throws — so payment flows continue when a peer is down.
 */
class FeignFallbackTest {

    @Test
    void bookingFallback_returnsNull() {
        BookingClientFallback fb = new BookingClientFallback();
        assertNull(fb.getBooking(1L));
    }

    @Test
    void complianceFallback_swallowsAudit() {
        ComplianceClientFallback fb = new ComplianceClientFallback();
        AuditLogCreateRequest req = new AuditLogCreateRequest("PAYMENT_COMPLETED", "Payment", 1L, "system", "details");
        assertDoesNotThrow(() -> fb.logAudit(req));
    }

    @Test
    void notificationFallback_swallowsCall() {
        NotificationClientFallback fb = new NotificationClientFallback();
        NotificationCreateRequest req = new NotificationCreateRequest(1L, "PAYMENT_RECEIVED", "t", "m");
        assertDoesNotThrow(() -> fb.createNotification(req));
    }
}
