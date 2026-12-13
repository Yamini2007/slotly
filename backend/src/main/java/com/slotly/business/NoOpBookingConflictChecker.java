package com.slotly.business;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Default Phase 3 fallback used before Phase 4 introduces the bookings table.
 * Replaced automatically once Phase 4 registers a JPA-backed BookingConflictChecker bean.
 */
@Component
@ConditionalOnMissingBean(value = BookingConflictChecker.class, ignored = NoOpBookingConflictChecker.class)
public class NoOpBookingConflictChecker implements BookingConflictChecker {

    @Override
    public boolean hasBookingsForService(Long serviceId) {
        return false;
    }

    @Override
    public List<AffectedBookingSummary> findConflictsForHoliday(
            Long businessId, LocalDate holidayDate, ZoneId businessZone) {
        return List.of();
    }

    @Override
    public List<AffectedBookingSummary> findConflictsForWorkingHours(
            Long businessId, List<WorkingHoursRule> newRules, ZoneId businessZone) {
        return List.of();
    }
}
