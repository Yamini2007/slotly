package com.slotly.business.dto;

import com.slotly.business.Holiday;
import java.time.LocalDate;

/**
 * Business holiday response DTO.
 */
public record HolidayResponse(
        Long id,
        LocalDate holidayDate,
        String reason
) {
    public static HolidayResponse from(Holiday h) {
        return new HolidayResponse(h.getId(), h.getHolidayDate(), h.getReason());
    }
}
