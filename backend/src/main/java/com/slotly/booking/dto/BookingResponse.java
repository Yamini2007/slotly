package com.slotly.booking.dto;

import com.slotly.booking.Booking;
import com.slotly.booking.BookingStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record BookingResponse(
        Long id,
        Long businessId,
        String businessName,
        String businessTimeZone,
        Long serviceId,
        String serviceName,
        int durationMinutes,
        BigDecimal price,
        Long customerId,
        String customerName,
        Instant startTime,
        Instant endTime,
        BookingStatus status,
        String notes,
        Instant createdAt
) {
    public static BookingResponse from(Booking b) {
        return new BookingResponse(
                b.getId(),
                b.getBusiness().getId(),
                b.getBusiness().getName(),
                b.getBusiness().getTimeZone(),
                b.getService().getId(),
                b.getService().getName(),
                b.getService().getDurationMinutes(),
                b.getService().getPrice(),
                b.getCustomer().getId(),
                b.getCustomer().getName(),
                b.getStartTime(),
                b.getEndTime(),
                b.getStatus(),
                b.getNotes(),
                b.getCreatedAt()
        );
    }
}
