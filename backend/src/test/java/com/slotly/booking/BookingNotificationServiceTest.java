package com.slotly.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.slotly.business.Business;
import com.slotly.business.ServiceOffering;
import com.slotly.user.Role;
import com.slotly.user.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingNotificationServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private BookingRepository bookingRepository;

    private BookingNotificationService notificationService;
    private Booking booking;

    @BeforeEach
    void setUp() {
        notificationService = new BookingNotificationService(mailSender, "noreply@slotly.local", true);

        User owner = new User("Owner", "owner@example.com", "hash", Role.OWNER, "UTC");
        User customer = new User("Alice", "alice@example.com", "hash", Role.CUSTOMER, "Asia/Kolkata");
        Business business = new Business(owner, "Harbor Spa", "Wellness", null, "New York", null, "America/New_York");
        ServiceOffering service = new ServiceOffering(business, "Facial", null, 45, new BigDecimal("70.00"));

        booking = new Booking(
                business,
                service,
                customer,
                Instant.parse("2027-01-11T15:00:00Z"),
                Instant.parse("2027-01-11T15:45:00Z"),
                null);
        ReflectionTestUtils.setField(booking, "id", 77L);
    }

    @Test
    void confirmationEmailIncludesCustomerAndBusinessTimeZones() {
        notificationService.sendBookingConfirmation(booking);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage msg = captor.getValue();

        assertThat(msg.getTo()).containsExactly("alice@example.com");
        assertThat(msg.getSubject()).contains("Booking Confirmed");
        assertThat(msg.getText()).contains("Your Time:").contains("Business Time:").contains("#77");
    }

    @Test
    void mailFailureIsSwallowedGracefully() {
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatCode(() -> notificationService.sendBookingCancelled(booking))
                .doesNotThrowAnyException();
    }

    @Test
    void reminderSchedulerMarksBookingsAndSendsReminders() {
        when(bookingRepository.findByStatusAndReminderSentFalseAndStartTimeBetween(
                eq(BookingStatus.CONFIRMED), any(), any()))
                .thenReturn(List.of(booking));

        BookingReminderScheduler scheduler = new BookingReminderScheduler(bookingRepository, notificationService);
        int count = scheduler.sendUpcomingReminders();

        assertThat(count).isEqualTo(1);
        assertThat(booking.isReminderSent()).isTrue();
        verify(mailSender).send(any(SimpleMailMessage.class));
        verify(bookingRepository).save(booking);
    }
}
