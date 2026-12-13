package com.slotly.business.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * Replaces or updates the business's weekly working hours.
 */
public record WorkingHoursUpdateRequest(
        @NotEmpty(message = "At least one day schedule is required")
        @Valid
        List<WorkingHoursItemRequest> days
) {
}
