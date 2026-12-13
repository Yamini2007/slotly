package com.slotly.business.dto;

import com.slotly.business.WorkingHours;
import java.time.LocalTime;

/**
 * Weekly schedule rule returned by the API.
 */
public record WorkingHoursResponse(
        short dayOfWeek,
        LocalTime startTime,
        LocalTime endTime,
        boolean closed
) {
    public static WorkingHoursResponse from(WorkingHours wh) {
        return new WorkingHoursResponse(wh.getDayOfWeek(), wh.getStartTime(), wh.getEndTime(), wh.isClosed());
    }
}
