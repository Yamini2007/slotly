package com.slotly.common;

import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Shared helper for validating and normalizing IANA time zone IDs (e.g. "Asia/Kolkata").
 */
public final class TimeZoneUtils {

    private TimeZoneUtils() {
    }

    public static String validateOrDefaultUtc(String timeZone) {
        if (timeZone == null || timeZone.isBlank()) {
            return "UTC";
        }
        return parseZoneId(timeZone).getId();
    }

    public static ZoneId parseZoneId(String timeZone) {
        if (timeZone == null || timeZone.isBlank()) {
            throw new IllegalArgumentException("Time zone is required");
        }
        String trimmed = timeZone.trim();
        try {
            return ZoneId.of(trimmed);
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Invalid IANA time zone: " + trimmed);
        }
    }
}
