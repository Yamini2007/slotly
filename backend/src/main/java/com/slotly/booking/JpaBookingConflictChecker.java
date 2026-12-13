package com.slotly.booking;

import com.slotly.business.AffectedBookingSummary;
import com.slotly.business.BookingConflictChecker;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class JpaBookingConflictChecker implements BookingConflictChecker {

    private final BookingRepository bookingRepository;

    public JpaBookingConflictChecker(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    @Override
    public boolean hasBookingsForService(Long serviceId) {
        return bookingRepository.existsByServiceId(serviceId);
    }

    @Override
    public List<AffectedBookingSummary> findConflictsForHoliday(
            Long businessId, LocalDate holidayDate, ZoneId businessZone) {
        Instant dayStart = holidayDate.atStartOfDay(businessZone).toInstant();
        Instant dayEnd = holidayDate.plusDays(1).atStartOfDay(businessZone).toInstant();
        return bookingRepository
                .findByBusinessIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThanOrderByStartTimeAsc(
                        businessId, BookingStatus.CONFIRMED, dayEnd, dayStart)
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    public List<AffectedBookingSummary> findConflictsForWorkingHours(
            Long businessId, List<WorkingHoursRule> newRules, ZoneId businessZone) {
        Map<Short, WorkingHoursRule> rulesByDay = new HashMap<>();
        for (WorkingHoursRule rule : newRules) {
            rulesByDay.put(rule.dayOfWeek(), rule);
        }

        return bookingRepository
                .findByBusinessIdAndStatusAndEndTimeAfterOrderByStartTimeAsc(
                        businessId, BookingStatus.CONFIRMED, Instant.now())
                .stream()
                .filter(booking -> !fitsWithinRules(booking, rulesByDay, businessZone))
                .map(this::toSummary)
                .toList();
    }

    private boolean fitsWithinRules(
            Booking booking,
            Map<Short, WorkingHoursRule> rulesByDay,
            ZoneId businessZone) {
        ZonedDateTime localStart = booking.getStartTime().atZone(businessZone);
        ZonedDateTime localEnd = booking.getEndTime().atZone(businessZone);
        WorkingHoursRule rule = rulesByDay.get((short) localStart.getDayOfWeek().getValue());
        if (rule == null || rule.closed() || rule.startTime() == null || rule.endTime() == null) {
            return false;
        }
        return localStart.toLocalDate().equals(localEnd.toLocalDate())
                && !localStart.toLocalTime().isBefore(rule.startTime())
                && !localEnd.toLocalTime().isAfter(rule.endTime());
    }

    private AffectedBookingSummary toSummary(Booking booking) {
        return new AffectedBookingSummary(
                booking.getId(),
                booking.getService().getName(),
                booking.getCustomer().getName(),
                booking.getStartTime(),
                booking.getEndTime()
        );
    }
}
