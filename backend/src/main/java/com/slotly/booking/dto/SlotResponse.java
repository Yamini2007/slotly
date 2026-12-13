package com.slotly.booking.dto;

import java.time.Instant;

public record SlotResponse(
        Instant startTime,
        Instant endTime
) {
}
