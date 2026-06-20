package com.example.authservice.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;

/** Verifies each handler maps its exception to the correct status code and ApiError body. */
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
        ResponseEntity<ApiError> resp = handler.handleBadRequest(new BadRequestException("bad input"));

        assertEquals(HttpStatus.BAD_REQUEST, resp.getStatusCode());
        assertEquals(400, resp.getBody().getStatus());
        assertEquals("bad input", resp.getBody().getMessage());
    }

    @Test
    void accessDenied_maps403_withGenericMessage() {
        ResponseEntity<ApiError> resp = handler.handleAccessDenied(new AccessDeniedException("nope"));

        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
        assertEquals(403, resp.getBody().getStatus());
        assertEquals("Access denied", resp.getBody().getMessage());
    }

    @Test
    void general_maps500() {
        ResponseEntity<ApiError> resp = handler.handleGeneral(new RuntimeException("boom"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, resp.getStatusCode());
        assertEquals(500, resp.getBody().getStatus());
        assertEquals("boom", resp.getBody().getMessage());
    }
}
