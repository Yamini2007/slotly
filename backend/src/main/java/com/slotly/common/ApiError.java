package com.slotly.common;

import com.slotly.business.AffectedBookingSummary;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Standard JSON error payload returned by GlobalExceptionHandler.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors,
        List<AffectedBookingSummary> affectedBookings
) {
    public ApiError(int status, String error, String message) {
        this(Instant.now(), status, error, message, null, null);
    }

    public ApiError(
            Instant timestamp,
            int status,
            String error,
            String message,
            Map<String, String> fieldErrors) {
        this(timestamp, status, error, message, fieldErrors, null);
    }
}
