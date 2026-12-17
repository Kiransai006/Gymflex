package com.gymflex.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void preservesSafeApiErrorStatusCodeAndDetail() {
        var problem = handler.api(ApiException.conflict("SLOT_FULL", "The slot is full"));

        assertEquals(HttpStatus.CONFLICT.value(), problem.getStatus());
        assertEquals("The slot is full", problem.getDetail());
        assertEquals("SLOT_FULL", problem.getProperties().get("code"));
    }

    @Test
    void hidesUnexpectedExceptionDetailsFromTheResponse() {
        var problem = handler.unexpected(new IllegalStateException("database password leaked"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), problem.getStatus());
        assertEquals("INTERNAL_ERROR", problem.getProperties().get("code"));
        assertFalse(problem.getDetail().contains("database password"));
    }

    @Test
    void letsAccessDeniedExceptionReachSpringSecurity() {
        AccessDeniedException denied = new AccessDeniedException("denied");

        assertEquals(denied, assertThrows(AccessDeniedException.class, () -> handler.denied(denied)));
    }
}
