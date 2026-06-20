package com.example.bookingservice.service;

import com.example.bookingservice.client.ComplianceClient;
import com.example.bookingservice.client.InventoryClient;
import com.example.bookingservice.client.InvoiceClient;
import com.example.bookingservice.client.NotificationClient;
import com.example.bookingservice.client.UserClient;
import com.example.bookingservice.client.dto.CreateInvoiceRequest;
import com.example.bookingservice.client.dto.InvoiceResponse;
import com.example.bookingservice.client.dto.UserSummaryResponse;
import com.example.bookingservice.dto.request.BookingRequest;
import com.example.bookingservice.dto.response.BookingResponse;
import com.example.bookingservice.entity.Booking;
import com.example.bookingservice.exception.BadRequestException;
import com.example.bookingservice.exception.ResourceNotFoundException;
import com.example.bookingservice.repository.BookingRepository;
import com.example.bookingservice.service.impl.BookingServiceImpl;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Category 7: booking orchestration. Creating a booking must fan out to inventory (decrement),
 * payment (invoice create + settle), notification, compliance (audit) and itinerary — all Feign
 * clients mocked — and any downstream failure must NOT fail the booking.
 */
@ExtendWith(MockitoExtension.class)
class BookingOrchestrationTest {

    @Mock private BookingRepository repo;
    @Mock private NotificationClient notificationClient;
    @Mock private ComplianceClient complianceClient;
    @Mock private InvoiceClient invoiceClient;
    @Mock private UserClient userClient;
    @Mock private InventoryClient inventoryClient;
    @Mock private ItineraryService itineraryService;

    @InjectMocks private BookingServiceImpl service;

    private BookingRequest personalRequest() {
        BookingRequest r = new BookingRequest();
        r.setCustomerId(1L); r.setPartnerId(2L); r.setItemType("FLIGHT");
        r.setDate(LocalDate.now()); r.setAmount(new BigDecimal("5500.00"));
        r.setPurpose("PERSONAL");
        r.setInventoryId(7L);
        r.setPaymentMethod("UPI");
        return r;
    }

    private void saveAssignsId(long id) {
        when(repo.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getBookingId() == null) b.setBookingId(id);
            return b;
        });
    }

    @Test
    void createPersonal_confirmsAndOrchestratesAllSideEffects() {
        saveAssignsId(100L);
        when(invoiceClient.createInvoice(any(CreateInvoiceRequest.class)))
                .thenAnswer(inv -> {
                    InvoiceResponse ir = new InvoiceResponse();
                    ir.setInvoiceId(55L);
                    ir.setBookingId(100L);
                    ir.setStatus("SENT");
                    return ir;
                });

        BookingResponse resp = service.create(personalRequest());

        assertEquals("CONFIRMED", resp.getStatus());
        verify(inventoryClient).decrement(7L);                     // inventory decrement
        verify(invoiceClient).createInvoice(any());                // invoice created
        verify(invoiceClient).settleInvoice(eq(55L), eq("UPI"));   // invoice paid with chosen method
        verify(notificationClient).createNotification(any());      // traveler notified
        verify(complianceClient).logAudit(any());                  // audit logged
        verify(itineraryService).autoCreate(eq(1L), eq(100L), any(LocalDate.class)); // itinerary attach
    }

    @Test
    void createBusiness_staysPendingAndNotifiesManager_noSettle() {
        BookingRequest r = personalRequest();
        r.setPurpose("BUSINESS");
        r.setInventoryId(null);
        r.setApproverManagerEmail("mgr@acme.com");
        saveAssignsId(101L);
        UserSummaryResponse manager = new UserSummaryResponse();
        manager.setUserId(9L);
        manager.setEmail("mgr@acme.com");
        when(userClient.getByEmail("mgr@acme.com")).thenReturn(manager);

        BookingResponse resp = service.create(r);

        assertEquals("PENDING", resp.getStatus());
        verify(invoiceClient, never()).settleInvoice(any(), any());
        // Traveler notification + manager approval-needed notification => at least 2 notifications.
        verify(notificationClient, atLeast(2)).createNotification(any());
    }

    @Test
    void createPersonal_inventoryDecrementFails_bookingStillConfirmed() {
        saveAssignsId(102L);
        doThrow(new RuntimeException("inventory down")).when(inventoryClient).decrement(7L);
        when(invoiceClient.createInvoice(any())).thenReturn(null); // payment also degraded

        BookingResponse resp = service.create(personalRequest());

        assertEquals("CONFIRMED", resp.getStatus());      // downstream failure does NOT fail booking
        verify(repo).save(any(Booking.class));
        verify(invoiceClient, never()).settleInvoice(any(), any()); // null invoice => no settle attempt
    }

    @Test
    void reject_pending_transitionsToCancelled_andAudits() {
        Booking b = new Booking();
        b.setBookingId(5L); b.setCustomerId(1L); b.setItemType("FLIGHT");
        b.setDate(LocalDate.now()); b.setStatus(Booking.Status.PENDING);
        b.setPurpose(com.example.bookingservice.entity.BookingPurpose.BUSINESS);
        b.setAmount(new BigDecimal("10.00"));
        when(repo.findById(5L)).thenReturn(Optional.of(b));
        when(repo.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse resp = service.reject(5L);

        assertEquals("CANCELLED", resp.getStatus());
        verify(complianceClient).logAudit(any());
        verify(notificationClient).createNotification(any());
    }

    @Test
    void reject_nonPending_throwsBadRequest() {
        Booking b = new Booking();
        b.setBookingId(5L); b.setStatus(Booking.Status.CONFIRMED);
        when(repo.findById(5L)).thenReturn(Optional.of(b));

        assertThrows(BadRequestException.class, () -> service.reject(5L));
        verify(repo, never()).save(any());
    }

    @Test
    void cancel_restoresInventoryAndVoidsInvoice() {
        Booking b = new Booking();
        b.setBookingId(6L); b.setCustomerId(1L); b.setItemType("HOTEL");
        b.setDate(LocalDate.now()); b.setStatus(Booking.Status.CONFIRMED);
        b.setPurpose(com.example.bookingservice.entity.BookingPurpose.PERSONAL);
        b.setAmount(new BigDecimal("10.00"));
        b.setInventoryId(7L);
        when(repo.findById(6L)).thenReturn(Optional.of(b));
        when(repo.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        BookingResponse resp = service.cancel(6L);

        assertEquals("CANCELLED", resp.getStatus());
        verify(inventoryClient).increment(7L);
        verify(invoiceClient).cancelByBookingId(6L);
        verify(complianceClient).logAudit(any());
    }

    @Test
    void cancel_completedBooking_throwsBadRequest() {
        Booking b = new Booking();
        b.setBookingId(6L); b.setStatus(Booking.Status.COMPLETED);
        when(repo.findById(6L)).thenReturn(Optional.of(b));

        assertThrows(BadRequestException.class, () -> service.cancel(6L));
        verify(repo, never()).save(any());
    }

    @Test
    void getById_notFound_throws() {
        when(repo.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(404L));
    }

    @Test
    void update_notFound_throws() {
        when(repo.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.update(404L, personalRequest()));
    }
}
