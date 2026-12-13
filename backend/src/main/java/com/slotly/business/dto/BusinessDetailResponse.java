package com.slotly.business.dto;

import java.util.List;

/**
 * Full public business view: profile, active services, weekly hours, and holidays.
 */
public record BusinessDetailResponse(
        BusinessResponse business,
        List<ServiceResponse> services,
        List<WorkingHoursResponse> workingHours,
        List<HolidayResponse> holidays
) {
}
