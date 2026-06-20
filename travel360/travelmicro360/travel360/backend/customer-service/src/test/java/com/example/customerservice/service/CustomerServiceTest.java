package com.example.customerservice.service;

import com.example.customerservice.dto.request.CustomerRequest;
import com.example.customerservice.dto.response.CustomerResponse;
import com.example.customerservice.entity.Customer;
import com.example.customerservice.exception.ResourceNotFoundException;
import com.example.customerservice.repository.CustomerRepository;
import com.example.customerservice.service.impl.CustomerServiceImpl;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock private CustomerRepository repo;
    @InjectMocks private CustomerServiceImpl service;

    private Customer sample;

    @BeforeEach
    void setUp() {
        sample = new Customer();
        sample.setCustomerId(1L);
        sample.setName("Manu Gupta");
        sample.setEmail("manu@example.com");
        sample.setPhone("9876543210");
        sample.setAddress("Bengaluru, IN");
        sample.setUserId(101L);
    }

    @Test
    void shouldCreateCustomerSuccessfully() {
        CustomerRequest req = new CustomerRequest();
        req.setName("Manu Gupta");
        req.setEmail("manu@example.com");
        req.setPhone("9876543210");
        req.setAddress("Bengaluru, IN");
        req.setUserId(101L);
        when(repo.save(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setCustomerId(1L);
            return c;
        });

        CustomerResponse result = service.create(req);

        assertEquals("Manu Gupta", result.getName());
        assertEquals("manu@example.com", result.getEmail());
        assertEquals(101L, result.getUserId());
        verify(repo, times(1)).save(any(Customer.class));
    }

    @Test
    void shouldUpdateCustomerSuccessfully() {
        when(repo.findById(1L)).thenReturn(Optional.of(sample));
        when(repo.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));
        CustomerRequest req = new CustomerRequest();
        req.setName("Manu G.");
        req.setEmail("manu.g@example.com");
        req.setPhone("9999999999");
        req.setAddress("Hyderabad, IN");
        req.setUserId(101L);

        CustomerResponse result = service.update(1L, req);

        assertEquals("Manu G.", result.getName());
        assertEquals("manu.g@example.com", result.getEmail());
        verify(repo, times(1)).save(any(Customer.class));
    }

    @Test
    void shouldThrowWhenUpdatingNonExistentCustomer() {
        when(repo.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.update(999L, new CustomerRequest()));
        verify(repo, never()).save(any());
    }

    @Test
    void shouldThrowWhenCustomerNotFound() {
        when(repo.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getById(999L));
    }

    @Test
    void shouldThrowWhenDeletingNonExistentCustomer() {
        when(repo.existsById(999L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.delete(999L));
        verify(repo, never()).deleteById(any(Long.class));
    }

    // ---------------------------------------------------------------------
    // Extended edge / failure / mapping coverage
    // ---------------------------------------------------------------------

    @Test
    void getById_shouldReturnFullyMappedDto() {
        LocalDateTime created = LocalDateTime.of(2025, 1, 2, 3, 4, 5);
        sample.setCreatedAt(created);
        when(repo.findById(1L)).thenReturn(Optional.of(sample));

        CustomerResponse result = service.getById(1L);

        // Asserts the inline entity -> DTO mapping in CustomerServiceImpl.toRes(...)
        assertEquals(1L, result.getCustomerId());
        assertEquals("Manu Gupta", result.getName());
        assertEquals("manu@example.com", result.getEmail());
        assertEquals("9876543210", result.getPhone());
        assertEquals("Bengaluru, IN", result.getAddress());
        assertEquals(101L, result.getUserId());
        assertEquals(created, result.getCreatedAt());
    }

    @Test
    void create_shouldPersistRequestFieldsOntoEntity() {
        CustomerRequest req = new CustomerRequest();
        req.setName("New Person");
        req.setEmail("new@example.com");
        req.setPhone("1112223333");
        req.setAddress("Pune, IN");
        req.setUserId(202L);

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        when(repo.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(req);

        verify(repo).save(captor.capture());
        Customer saved = captor.getValue();
        assertEquals("New Person", saved.getName());
        assertEquals("new@example.com", saved.getEmail());
        assertEquals("1112223333", saved.getPhone());
        assertEquals("Pune, IN", saved.getAddress());
        assertEquals(202L, saved.getUserId());
    }

    @Test
    void update_shouldOverwriteExistingEntityFields() {
        when(repo.findById(1L)).thenReturn(Optional.of(sample));
        when(repo.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));
        CustomerRequest req = new CustomerRequest();
        req.setName("Manu G.");
        req.setEmail("manu.g@example.com");
        req.setPhone("9999999999");
        req.setAddress("Hyderabad, IN");
        req.setUserId(303L);

        service.update(1L, req);

        // The same managed entity instance is mutated then saved.
        assertEquals("Manu G.", sample.getName());
        assertEquals("manu.g@example.com", sample.getEmail());
        assertEquals("9999999999", sample.getPhone());
        assertEquals("Hyderabad, IN", sample.getAddress());
        assertEquals(303L, sample.getUserId());
    }

    @Test
    void getAll_shouldMapEachEntityToDto() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Customer> page = new PageImpl<>(List.of(sample), pageable, 1);
        when(repo.findAll(pageable)).thenReturn(page);

        Page<CustomerResponse> result = service.getAll(pageable);

        assertEquals(1, result.getTotalElements());
        CustomerResponse dto = result.getContent().get(0);
        assertEquals("Manu Gupta", dto.getName());
        assertEquals("manu@example.com", dto.getEmail());
        assertEquals(1L, dto.getCustomerId());
    }

    @Test
    void delete_shouldRemoveExistingCustomer() {
        when(repo.existsById(1L)).thenReturn(true);

        service.delete(1L);

        verify(repo, times(1)).deleteById(eq(1L));
    }
}
