package com.slotly.business.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalTime;

/**
 * Schedule entry for one ISO day of week (1 = Monday .. 7 = Sunday).
 */
public record WorkingHoursItemRequest(
        @Min(value = 1, message = "dayOfWeek must be between 1 (Mon) and 7 (Sun)")
        @Max(value = 7, message = "dayOfWeek must be between 1 (Mon) and 7 (Sun)")
        short dayOfWeek,

        LocalTime startTime,
        LocalTime endTime,
        boolean closed
) {
}
