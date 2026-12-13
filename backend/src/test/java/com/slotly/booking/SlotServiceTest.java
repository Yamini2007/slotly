package com.slotly.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.slotly.booking.dto.SlotResponse;
import com.slotly.business.Business;
import com.slotly.business.BusinessRepository;
import com.slotly.business.HolidayRepository;
import com.slotly.business.ServiceOffering;
import com.slotly.business.ServiceOfferingRepository;
import com.slotly.business.WorkingHours;
import com.slotly.business.WorkingHoursRepository;
import com.slotly.user.Role;
import com.slotly.user.User;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SlotServiceTest {

    @Mock
    private BusinessRepository businessRepository;

    @Mock
    private ServiceOfferingRepository serviceRepository;

    @Mock
    private WorkingHoursRepository workingHoursRepository;

    @Mock
    private HolidayRepository holidayRepository;

    @Mock
    private BookingRepository bookingRepository;

    private SlotService slotService;
    private Business business;
    private ServiceOffering service;
    private User customer;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-21T04:00:00Z"), ZoneOffset.UTC);
        slotService = new SlotService(
                businessRepository,
                serviceRepository,
                workingHoursRepository,
                holidayRepository,
                bookingRepository,
                fixedClock);

        User owner = new User("Owner", "owner@example.com", "hash", Role.OWNER, "Asia/Kolkata");
        ReflectionTestUtils.setField(owner, "id", 1L);
        customer = new User("Customer", "cust@example.com", "hash", Role.CUSTOMER, "UTC");
        ReflectionTestUtils.setField(customer, "id", 2L);

        business = new Business(owner, "Studio", "Salon", null, "Bengaluru", null, "Asia/Kolkata");
        ReflectionTestUtils.setField(business, "id", 10L);

        service = new ServiceOffering(business, "Haircut", null, 30, new BigDecimal("30.00"));
        ReflectionTestUtils.setField(service, "id", 100L);
    }

    @Test
    void getAvailableSlotsGeneratesSlotsInBusinessTimeZoneAndSkipsPastAndBooked() {
        LocalDate monday = LocalDate.of(2026, 12, 21);
        WorkingHours hours = new WorkingHours(
                business, (short) 1, LocalTime.of(9, 0), LocalTime.of(11, 0), false);

        Booking existing = new Booking(
                business,
                service,
                customer,
                Instant.parse("2026-12-21T04:30:00Z"),
                Instant.parse("2026-12-21T05:00:00Z"),
                null);

        when(businessRepository.findById(10L)).thenReturn(Optional.of(business));
        when(serviceRepository.findByIdAndBusinessId(100L, 10L)).thenReturn(Optional.of(service));
        when(holidayRepository.existsByBusinessIdAndHolidayDate(10L, monday)).thenReturn(false);
        when(workingHoursRepository.findByBusinessIdAndDayOfWeek(10L, (short) 1))
                .thenReturn(Optional.of(hours));
        when(bookingRepository
                .findByBusinessIdAndStatusInAndStartTimeLessThanAndEndTimeGreaterThanOrderByStartTimeAsc(
                        eq(10L), any(), any(), any()))
                .thenReturn(List.of(existing));

        List<SlotResponse> slots = slotService.getAvailableSlots(10L, 100L, monday);

        assertThat(slots).containsExactly(
                new SlotResponse(Instant.parse("2026-12-21T04:00:00Z"), Instant.parse("2026-12-21T04:30:00Z")),
                new SlotResponse(Instant.parse("2026-12-21T05:00:00Z"), Instant.parse("2026-12-21T05:30:00Z"))
        );
    }

    @Test
    void getAvailableSlotsReturnsEmptyOnHolidayOrClosedDay() {
        LocalDate date = LocalDate.of(2026, 12, 25);
        when(businessRepository.findById(10L)).thenReturn(Optional.of(business));
        when(serviceRepository.findByIdAndBusinessId(100L, 10L)).thenReturn(Optional.of(service));
        when(holidayRepository.existsByBusinessIdAndHolidayDate(10L, date)).thenReturn(true);

        assertThat(slotService.getAvailableSlots(10L, 100L, date)).isEmpty();

        when(holidayRepository.existsByBusinessIdAndHolidayDate(10L, date)).thenReturn(false);
        WorkingHours closed = new WorkingHours(business, (short) 5, null, null, true);
        when(workingHoursRepository.findByBusinessIdAndDayOfWeek(10L, (short) 5))
                .thenReturn(Optional.of(closed));

        assertThat(slotService.getAvailableSlots(10L, 100L, date)).isEmpty();
    }

    @Test
    void getAvailableSlotsRejectsInactiveService() {
        service.deactivate();
        when(businessRepository.findById(10L)).thenReturn(Optional.of(business));
        when(serviceRepository.findByIdAndBusinessId(100L, 10L)).thenReturn(Optional.of(service));

        assertThatThrownBy(() -> slotService.getAvailableSlots(10L, 100L, LocalDate.of(2026, 12, 21)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not currently active");
    }
}
