package com.slotly.common;

import java.time.Instant;
import java.util.Map;

/**
 * Standard JSON error payload returned by GlobalExceptionHandler.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors
) {
    public ApiError(int status, String error, String message) {
        this(Instant.now(), status, error, message, null);
    }
}
