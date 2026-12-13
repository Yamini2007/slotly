package com.slotly.booking;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class BookingNotificationService {

    private static final Logger log = LoggerFactory.getLogger(BookingNotificationService.class);
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("EEE, MMM d yyyy HH:mm z");

    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final boolean mailEnabled;

    @Autowired
    public BookingNotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${app.mail.from:noreply@slotly.local}") String fromAddress,
            @Value("${app.mail.enabled:true}") boolean mailEnabled) {
        this(mailSenderProvider.getIfAvailable(), fromAddress, mailEnabled);
    }

    BookingNotificationService(
            JavaMailSender mailSender,
            String fromAddress,
            boolean mailEnabled) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.mailEnabled = mailEnabled;
    }

    public void sendBookingConfirmation(Booking booking) {
        String subject = "Booking Confirmed: " + booking.getService().getName()
                + " at " + booking.getBusiness().getName();
        String body = buildBody(
                "Your appointment is confirmed.",
                booking
        );
        send(booking.getCustomer().getEmail(), subject, body);
    }

    public void sendBookingRescheduled(Booking booking) {
        String subject = "Booking Rescheduled: " + booking.getService().getName()
                + " at " + booking.getBusiness().getName();
        String body = buildBody(
                "Your appointment time has been updated.",
                booking
        );
        send(booking.getCustomer().getEmail(), subject, body);
    }

    public void sendBookingCancelled(Booking booking) {
        String subject = "Booking Cancelled: " + booking.getService().getName()
                + " at " + booking.getBusiness().getName();
        String body = buildBody(
                "Your appointment has been cancelled.",
                booking
        );
        send(booking.getCustomer().getEmail(), subject, body);
    }

    public void sendBookingReminder(Booking booking) {
        String subject = "Reminder: Upcoming appointment at " + booking.getBusiness().getName();
        String body = buildBody(
                "This is a friendly reminder of your upcoming appointment.",
                booking
        );
        send(booking.getCustomer().getEmail(), subject, body);
    }

    private String buildBody(String intro, Booking booking) {
        ZoneId customerZone = ZoneId.of(booking.getCustomer().getTimeZone());
        ZoneId businessZone = ZoneId.of(booking.getBusiness().getTimeZone());
        Instant start = booking.getStartTime();
        Instant end = booking.getEndTime();

        return """
                Hi %s,

                %s

                Business: %s
                Service: %s (%d min)
                Your Time: %s - %s
                Business Time: %s - %s
                Booking Reference: #%d
                Status: %s

                Thank you for using Slotly.
                """.formatted(
                booking.getCustomer().getName(),
                intro,
                booking.getBusiness().getName(),
                booking.getService().getName(),
                booking.getService().getDurationMinutes(),
                FORMATTER.format(start.atZone(customerZone)),
                FORMATTER.format(end.atZone(customerZone)),
                FORMATTER.format(start.atZone(businessZone)),
                FORMATTER.format(end.atZone(businessZone)),
                booking.getId(),
                booking.getStatus()
        );
    }

    private void send(String to, String subject, String body) {
        if (!mailEnabled || mailSender == null) {
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
        } catch (MailException ex) {
            log.warn("Failed to send email to {} with subject '{}': {}", to, subject, ex.getMessage());
        }
    }
}
