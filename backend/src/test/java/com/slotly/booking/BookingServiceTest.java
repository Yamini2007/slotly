package com.slotly.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.slotly.booking.dto.BookingResponse;
import com.slotly.booking.dto.CreateBookingRequest;
import com.slotly.booking.dto.RescheduleBookingRequest;
import com.slotly.business.Business;
import com.slotly.business.BusinessRepository;
import com.slotly.business.BusinessService;
import com.slotly.business.ServiceOffering;
import com.slotly.business.ServiceOfferingRepository;
import com.slotly.common.ConflictException;
import com.slotly.user.Role;
import com.slotly.user.User;
import com.slotly.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private ServiceOfferingRepository serviceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BusinessService businessService;

    @Mock
    private SlotService slotService;

    @Mock
    private BookingNotificationService notificationService;

    @InjectMocks
    private BookingService bookingService;

    private User owner;
    private User customer;
    private Business business;
    private ServiceOffering service;

    @BeforeEach
    void setUp() {
        owner = new User("Owner", "owner@example.com", "hash", Role.OWNER, "UTC");
        ReflectionTestUtils.setField(owner, "id", 1L);

        customer = new User("Alice", "alice@example.com", "hash", Role.CUSTOMER, "Asia/Kolkata");
        ReflectionTestUtils.setField(customer, "id", 2L);

        business = new Business(owner, "Studio", "Salon", null, "Austin", null, "America/Chicago");
        ReflectionTestUtils.setField(business, "id", 10L);

        service = new ServiceOffering(business, "Haircut", null, 30, new BigDecimal("35.00"));
        ReflectionTestUtils.setField(service, "id", 100L);
    }

    @Test
    void createBookingSavesAndSendsConfirmationEmail() {
        Instant start = Instant.parse("2027-01-11T15:00:00Z");
        CreateBookingRequest request = new CreateBookingRequest(10L, 100L, start, "  Window seat  ");

        when(userRepository.findById(2L)).thenReturn(Optional.of(customer));
        when(businessRepository.findById(10L)).thenReturn(Optional.of(business));
        when(serviceRepository.findByIdAndBusinessId(100L, 10L)).thenReturn(Optional.of(service));
        when(bookingRepository.existsOverlapping(10L, SlotService.BLOCKING_STATUSES,
                start, Instant.parse("2027-01-11T15:30:00Z"))).thenReturn(false);
        when(bookingRepository.saveAndFlush(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            ReflectionTestUtils.setField(b, "id", 500L);
            return b;
        });

        BookingResponse response = bookingService.createBooking(2L, request);

        assertThat(response.id()).isEqualTo(500L);
        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.notes()).isEqualTo("Window seat");
        verify(notificationService).sendBookingConfirmation(any(Booking.class));
    }

    @Test
    void createBookingTranslatesDbExclusionViolationIntoConflictException() {
        Instant start = Instant.parse("2027-01-11T15:00:00Z");
        CreateBookingRequest request = new CreateBookingRequest(10L, 100L, start, null);

        when(userRepository.findById(2L)).thenReturn(Optional.of(customer));
        when(businessRepository.findById(10L)).thenReturn(Optional.of(business));
        when(serviceRepository.findByIdAndBusinessId(100L, 10L)).thenReturn(Optional.of(service));
        when(bookingRepository.existsOverlapping(any(), any(), any(), any())).thenReturn(false);
        when(bookingRepository.saveAndFlush(any(Booking.class)))
                .thenThrow(new DataIntegrityViolationException("no_overlapping_confirmed_bookings"));

        assertThatThrownBy(() -> bookingService.createBooking(2L, request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already booked");
    }

    @Test
    void rescheduleBookingUpdatesTimesResetsReminderAndNotifies() {
        Booking existing = new Booking(
                business, service, customer,
                Instant.parse("2027-01-11T15:00:00Z"),
                Instant.parse("2027-01-11T15:30:00Z"),
                null);
        ReflectionTestUtils.setField(existing, "id", 501L);
        existing.markReminderSent();

        Instant newStart = Instant.parse("2027-01-11T16:00:00Z");
        when(bookingRepository.findWithDetailsById(501L)).thenReturn(Optional.of(existing));
        when(bookingRepository.existsOverlappingExcluding(
                10L, 501L, SlotService.BLOCKING_STATUSES,
                newStart, Instant.parse("2027-01-11T16:30:00Z"))).thenReturn(false);
        when(bookingRepository.saveAndFlush(existing)).thenReturn(existing);

        BookingResponse response = bookingService.rescheduleBooking(
                2L, 501L, new RescheduleBookingRequest(newStart));

        assertThat(response.startTime()).isEqualTo(newStart);
        assertThat(existing.isReminderSent()).isFalse();
        verify(notificationService).sendBookingRescheduled(existing);
    }

    @Test
    void cancelBookingAllowsCustomerOrOwnerAndRejectsStrangers() {
        Booking existing = new Booking(
                business, service, customer,
                Instant.parse("2027-01-11T15:00:00Z"),
                Instant.parse("2027-01-11T15:30:00Z"),
                null);
        ReflectionTestUtils.setField(existing, "id", 502L);
        when(bookingRepository.findWithDetailsById(502L)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> bookingService.cancelBooking(999L, 502L))
                .isInstanceOf(AccessDeniedException.class);

        when(bookingRepository.save(existing)).thenReturn(existing);
        BookingResponse response = bookingService.cancelBooking(1L, 502L);
        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        verify(notificationService).sendBookingCancelled(existing);
    }

    @Test
    void completeBookingRequiresOwnerAndConfirmedStatus() {
        Booking existing = new Booking(
                business, service, customer,
                Instant.parse("2027-01-11T15:00:00Z"),
                Instant.parse("2027-01-11T15:30:00Z"),
                null);
        ReflectionTestUtils.setField(existing, "id", 503L);

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(bookingRepository.findWithDetailsById(503L)).thenReturn(Optional.of(existing));
        when(bookingRepository.save(existing)).thenReturn(existing);

        BookingResponse response = bookingService.completeBooking(1L, 503L);
        assertThat(response.status()).isEqualTo(BookingStatus.COMPLETED);

        assertThatThrownBy(() -> bookingService.completeBooking(1L, 503L))
                .isInstanceOf(ConflictException.class);
    }
}
