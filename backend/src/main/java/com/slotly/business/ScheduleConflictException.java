package com.slotly.business;

import java.util.List;

/**
 * Thrown when updating working hours or adding a holiday would invalidate
 * existing confirmed bookings. Mapped to HTTP 409 with affected bookings listed.
 */
public class ScheduleConflictException extends RuntimeException {

    private final List<AffectedBookingSummary> affectedBookings;

    public ScheduleConflictException(String message, List<AffectedBookingSummary> affectedBookings) {
        super(message);
        this.affectedBookings = List.copyOf(affectedBookings);
    }

    public List<AffectedBookingSummary> getAffectedBookings() {
        return affectedBookings;
    }
}
