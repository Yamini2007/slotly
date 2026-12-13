package com.slotly.business;

import java.time.Instant;

/**
 * Summary of an existing booking that blocks a working-hours change or holiday addition.
 */
public record AffectedBookingSummary(
        Long bookingId,
        String serviceName,
        String customerName,
        Instant startTime,
        Instant endTime
) {
}
