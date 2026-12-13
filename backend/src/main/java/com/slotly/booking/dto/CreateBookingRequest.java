package com.slotly.booking.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateBookingRequest(
        @NotNull(message = "businessId is required")
        Long businessId,

        @NotNull(message = "serviceId is required")
        Long serviceId,

        @NotNull(message = "startTime is required")
        Instant startTime,

        @Size(max = 500, message = "Notes must be at most 500 characters")
        String notes
) {
}
