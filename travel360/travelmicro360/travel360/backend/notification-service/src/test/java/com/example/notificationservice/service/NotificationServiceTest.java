package com.example.notificationservice.service;

import com.example.notificationservice.dto.request.NotificationRequest;
import com.example.notificationservice.dto.response.NotificationResponse;
import com.example.notificationservice.entity.Notification;
import com.example.notificationservice.exception.ResourceNotFoundException;
import com.example.notificationservice.repository.NotificationRepository;
import com.example.notificationservice.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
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
class NotificationServiceTest {

    @Mock private NotificationRepository repo;
    @InjectMocks private NotificationServiceImpl service;

    private Notification sample;

    @BeforeEach
    void setUp() {
        sample = new Notification();
        sample.setNotificationId(10L);
        sample.setUserId(1L);
        sample.setType(Notification.Type.BOOKING_CONFIRMED);
        sample.setTitle("Booking Confirmed");
        sample.setMessage("Your flight is booked.");
        sample.setIsRead(false);
        sample.setSentAt(LocalDateTime.now());
    }

    @Test
    void shouldCreateNotificationSuccessfully() {
        NotificationRequest req = new NotificationRequest();
        req.setUserId(1L);
        req.setType("BOOKING_CONFIRMED");
        req.setTitle("Booking Confirmed");
        req.setMessage("Your flight is booked.");
        when(repo.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setNotificationId(10L);
            return n;
        });

        NotificationResponse result = service.create(req);

        assertEquals("BOOKING_CONFIRMED", result.getType());
        assertEquals("Booking Confirmed", result.getTitle());
        assertEquals(1L, result.getUserId());
        verify(repo, times(1)).save(any(Notification.class));
    }

    @Test
    void shouldReturnNotificationById() {
        when(repo.findById(10L)).thenReturn(Optional.of(sample));

        NotificationResponse result = service.getById(10L);

        assertEquals(10L, result.getNotificationId());
        assertEquals("BOOKING_CONFIRMED", result.getType());
    }

    @Test
    void shouldThrowWhenNotificationNotFound() {
        when(repo.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getById(999L));
    }

    @Test
    void shouldThrowWhenDeletingNonExistentNotification() {
        when(repo.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.delete(999L));
        verify(repo, never()).deleteById(any(Long.class));
    }

    @Test
    void shouldMarkNotificationAsRead() {
        when(repo.findById(10L)).thenReturn(Optional.of(sample));
        when(repo.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationResponse result = service.markAsRead(10L);

        assertTrue(result.getIsRead());
        verify(repo, times(1)).save(sample);
    }

    @Test
    void shouldThrowWhenMarkingNonExistentAsRead() {
        when(repo.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.markAsRead(999L));
        verify(repo, never()).save(any(Notification.class));
    }

    // ---- extended edge / failure / mapping cases ----

    @Test
    void create_mapsRequestOntoEntity_andSetsDefaults() {
        NotificationRequest req = new NotificationRequest();
        req.setUserId(42L);
        req.setType("REMINDER");
        req.setTitle("Trip Reminder");
        req.setMessage("Your trip starts tomorrow.");
        when(repo.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(req);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repo).save(captor.capture());
        Notification saved = captor.getValue();
        assertEquals(42L, saved.getUserId());
        assertEquals(Notification.Type.REMINDER, saved.getType());
        assertEquals("Trip Reminder", saved.getTitle());
        assertEquals("Your trip starts tomorrow.", saved.getMessage());
        assertNotNull(saved.getSentAt(), "create() must stamp sentAt");
    }

    @Test
    void create_withInvalidType_throwsIllegalArgument() {
        NotificationRequest req = new NotificationRequest();
        req.setUserId(1L);
        req.setType("NOT_A_REAL_TYPE");
        req.setTitle("x");

        assertThrows(IllegalArgumentException.class, () -> service.create(req));
        verify(repo, never()).save(any(Notification.class));
    }

    @Test
    void create_acceptsEveryDeclaredType() {
        when(repo.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        for (Notification.Type t : Notification.Type.values()) {
            NotificationRequest req = new NotificationRequest();
            req.setUserId(1L);
            req.setType(t.name());
            req.setTitle("t");

            NotificationResponse resp = service.create(req);

            assertEquals(t.name(), resp.getType());
        }
    }

    @Test
    void getById_mapsAllEntityFieldsOntoResponse() {
        LocalDateTime sent = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
        sample.setSentAt(sent);
        sample.setMessage("Your flight is booked.");
        when(repo.findById(10L)).thenReturn(Optional.of(sample));

        NotificationResponse resp = service.getById(10L);

        assertEquals(10L, resp.getNotificationId());
        assertEquals(1L, resp.getUserId());
        assertEquals("BOOKING_CONFIRMED", resp.getType());
        assertEquals("Booking Confirmed", resp.getTitle());
        assertEquals("Your flight is booked.", resp.getMessage());
        assertFalse(resp.getIsRead());
        assertEquals(sent, resp.getSentAt());
        assertEquals(sample.getCreatedAt(), resp.getCreatedAt());
    }

    @Test
    void getAll_returnsMappedPage() {
        Pageable pageable = PageRequest.of(0, 5);
        Page<Notification> page = new PageImpl<>(List.of(sample), pageable, 1);
        when(repo.findAll(pageable)).thenReturn(page);

        Page<NotificationResponse> result = service.getAll(pageable);

        assertEquals(1, result.getTotalElements());
        NotificationResponse only = result.getContent().get(0);
        assertEquals(10L, only.getNotificationId());
        assertEquals("BOOKING_CONFIRMED", only.getType());
    }

    @Test
    void markAsRead_setsIsReadTrue_evenWhenAlreadyRead() {
        sample.setIsRead(true);
        when(repo.findById(10L)).thenReturn(Optional.of(sample));
        when(repo.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        NotificationResponse result = service.markAsRead(10L);

        assertTrue(result.getIsRead());
        assertTrue(sample.getIsRead());
    }

    @Test
    void delete_whenPresent_deletesById() {
        when(repo.existsById(10L)).thenReturn(true);

        service.delete(10L);

        verify(repo, times(1)).deleteById(10L);
    }
}
