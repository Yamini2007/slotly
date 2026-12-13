package com.slotly.business.dto;

/**
 * Returned when deleting a service: tells the caller whether it was hard-deleted
 * or soft-deactivated because bookings already reference it.
 */
public record ServiceDeleteResponse(
        String action,
        ServiceResponse service
) {
}
