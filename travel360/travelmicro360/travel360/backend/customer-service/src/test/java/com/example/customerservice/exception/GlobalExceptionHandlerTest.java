package com.example.customerservice.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies each handler maps its exception to the correct status code and {@link ApiError} body.
 * The customer-service handler only declares {@code handleNotFound} (404) and {@code handleBad} (400).
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void notFound_maps404() {
        ResponseEntity<ApiError> resp = handler.handleNotFound(new ResourceNotFoundException("missing"));

        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(404, resp.getBody().getStatus());
        assertEquals("missing", resp.getBody().getMessage());
        assertNotNull(resp.getBody().getTimestamp());
    }

    @Test
    void badRequest_maps400() {
        ResponseEntity<ApiError> resp = handler.handleBad(new BadRequestException("bad input"));

        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(400, resp.getBody().getStatus());
        assertEquals("bad input", resp.getBody().getMessage());
        assertNotNull(resp.getBody().getTimestamp());
    }
}
