package com.slotly.business.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Request body to mark a specific local date as a business holiday.
 */
public record HolidayRequest(
        @NotNull(message = "holidayDate is required")
        LocalDate holidayDate,

        @Size(max = 200, message = "Reason must be at most 200 characters")
        String reason
) {
}
