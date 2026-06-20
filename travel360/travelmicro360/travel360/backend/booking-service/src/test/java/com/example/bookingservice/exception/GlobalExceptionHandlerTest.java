package com.example.bookingservice.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies the exception handlers map to the correct status + ApiError body. */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void notFound_maps404() {
        ResponseEntity<ApiError> resp = handler.handleNotFound(new ResourceNotFoundException("missing"));
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertEquals(404, resp.getBody().getStatus());
        assertEquals("missing", resp.getBody().getMessage());
    }

    @Test
    void badRequest_maps400() {
        ResponseEntity<ApiError> resp = handler.handleBadRequest(new BadRequestException("bad"));
        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertEquals(400, resp.getBody().getStatus());
        assertEquals("bad", resp.getBody().getMessage());
    }
}
