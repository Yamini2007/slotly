package com.slotly.booking;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BookingReminderScheduler {

    private final BookingRepository bookingRepository;
    private final BookingNotificationService notificationService;

    public BookingReminderScheduler(
            BookingRepository bookingRepository,
            BookingNotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${app.reminder.interval-ms:900000}")
    @Transactional
    public int sendUpcomingReminders() {
        Instant now = Instant.now();
        Instant windowEnd = now.plus(24, ChronoUnit.HOURS);

        List<Booking> due = bookingRepository
                .findByStatusAndReminderSentFalseAndStartTimeBetween(
                        BookingStatus.CONFIRMED, now, windowEnd);

        for (Booking booking : due) {
            notificationService.sendBookingReminder(booking);
            booking.markReminderSent();
            bookingRepository.save(booking);
        }

        return due.size();
    }
}
