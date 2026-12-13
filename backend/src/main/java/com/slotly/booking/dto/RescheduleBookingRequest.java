package com.slotly.booking.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record RescheduleBookingRequest(
        @NotNull(message = "newStartTime is required")
        Instant newStartTime
) {
}
