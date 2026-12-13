package com.slotly.business;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Port used by Phase 3 business/schedule services to check existing bookings
 * without creating a circular dependency before Phase 4 adds the bookings table.
 */
public interface BookingConflictChecker {

    boolean hasBookingsForService(Long serviceId);

    List<AffectedBookingSummary> findConflictsForHoliday(
            Long businessId, LocalDate holidayDate, ZoneId businessZone);

    List<AffectedBookingSummary> findConflictsForWorkingHours(
            Long businessId, List<WorkingHoursRule> newRules, ZoneId businessZone);

    record WorkingHoursRule(short dayOfWeek, LocalTime startTime, LocalTime endTime, boolean closed) {
    }
}
