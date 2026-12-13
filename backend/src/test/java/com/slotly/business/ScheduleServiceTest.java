package com.slotly.business;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.slotly.business.dto.HolidayRequest;
import com.slotly.business.dto.HolidayResponse;
import com.slotly.business.dto.WorkingHoursItemRequest;
import com.slotly.business.dto.WorkingHoursResponse;
import com.slotly.business.dto.WorkingHoursUpdateRequest;
import com.slotly.common.ConflictException;
import com.slotly.common.ResourceNotFoundException;
import com.slotly.user.Role;
import com.slotly.user.User;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock
    private BusinessService businessService;

    @Mock
    private WorkingHoursRepository workingHoursRepository;

    @Mock
    private HolidayRepository holidayRepository;

    @Mock
    private BookingConflictChecker bookingConflictChecker;

    @InjectMocks
    private ScheduleService scheduleService;

    private Business business;

    @BeforeEach
    void setUp() {
        User owner = new User("Owner", "owner@example.com", "hash", Role.OWNER, "Asia/Kolkata");
        ReflectionTestUtils.setField(owner, "id", 1L);
        business = new Business(owner, "Clinic", "Health", null, "Mumbai", null, "Asia/Kolkata");
        ReflectionTestUtils.setField(business, "id", 20L);
    }

    @Test
    void getWorkingHoursReturnsBusinessSchedule() {
        WorkingHours monday = new WorkingHours(
                business, (short) 1, LocalTime.of(9, 0), LocalTime.of(17, 0), false);
        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(workingHoursRepository.findByBusinessIdOrderByDayOfWeekAsc(20L)).thenReturn(List.of(monday));

        List<WorkingHoursResponse> result = scheduleService.getWorkingHours(1L);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().dayOfWeek()).isEqualTo((short) 1);
        assertThat(result.getFirst().startTime()).isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    void updateWorkingHoursSavesWhenNoBookingConflictsExist() {
        WorkingHours monday = new WorkingHours(
                business, (short) 1, LocalTime.of(9, 0), LocalTime.of(17, 0), false);
        WorkingHoursItemRequest updateMonday = new WorkingHoursItemRequest(
                (short) 1, LocalTime.of(10, 0), LocalTime.of(18, 0), false);
        WorkingHoursUpdateRequest request = new WorkingHoursUpdateRequest(List.of(updateMonday));

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(workingHoursRepository.findByBusinessIdOrderByDayOfWeekAsc(20L))
                .thenReturn(List.of(monday));
        when(bookingConflictChecker.findConflictsForWorkingHours(
                eq(20L), anyList(), eq(ZoneId.of("Asia/Kolkata"))))
                .thenReturn(List.of());

        List<WorkingHoursResponse> result = scheduleService.updateWorkingHours(1L, request);

        verify(workingHoursRepository).save(monday);
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().startTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(result.getFirst().endTime()).isEqualTo(LocalTime.of(18, 0));
    }

    @Test
    void updateWorkingHoursBlocksAndReturnsAffectedBookingsWhenConflicting() {
        WorkingHours monday = new WorkingHours(
                business, (short) 1, LocalTime.of(9, 0), LocalTime.of(17, 0), false);
        WorkingHoursItemRequest closeMonday = new WorkingHoursItemRequest(
                (short) 1, null, null, true);
        WorkingHoursUpdateRequest request = new WorkingHoursUpdateRequest(List.of(closeMonday));

        AffectedBookingSummary affected = new AffectedBookingSummary(
                501L, "Consultation", "Alice",
                Instant.parse("2026-12-21T05:00:00Z"),
                Instant.parse("2026-12-21T05:30:00Z"));

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(workingHoursRepository.findByBusinessIdOrderByDayOfWeekAsc(20L))
                .thenReturn(List.of(monday));
        when(bookingConflictChecker.findConflictsForWorkingHours(
                eq(20L), anyList(), eq(ZoneId.of("Asia/Kolkata"))))
                .thenReturn(List.of(affected));

        assertThatThrownBy(() -> scheduleService.updateWorkingHours(1L, request))
                .isInstanceOf(ScheduleConflictException.class)
                .satisfies(ex -> {
                    ScheduleConflictException conflict = (ScheduleConflictException) ex;
                    assertThat(conflict.getAffectedBookings()).containsExactly(affected);
                });

        verify(workingHoursRepository, never()).save(any());
    }

    @Test
    void updateWorkingHoursRejectsInvalidTimeRangeAndDuplicateDays() {
        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);

        WorkingHoursUpdateRequest invalidRange = new WorkingHoursUpdateRequest(List.of(
                new WorkingHoursItemRequest((short) 2, LocalTime.of(18, 0), LocalTime.of(9, 0), false)));
        assertThatThrownBy(() -> scheduleService.updateWorkingHours(1L, invalidRange))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startTime must be before endTime");

        WorkingHoursUpdateRequest duplicateDays = new WorkingHoursUpdateRequest(List.of(
                new WorkingHoursItemRequest((short) 2, LocalTime.of(9, 0), LocalTime.of(12, 0), false),
                new WorkingHoursItemRequest((short) 2, LocalTime.of(13, 0), LocalTime.of(17, 0), false)));
        assertThatThrownBy(() -> scheduleService.updateWorkingHours(1L, duplicateDays))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate dayOfWeek");
    }

    @Test
    void addHolidaySavesWhenNoBookingConflictsExist() {
        LocalDate date = LocalDate.of(2026, 12, 25);
        HolidayRequest request = new HolidayRequest(date, "  Christmas  ");

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(holidayRepository.existsByBusinessIdAndHolidayDate(20L, date)).thenReturn(false);
        when(bookingConflictChecker.findConflictsForHoliday(20L, date, ZoneId.of("Asia/Kolkata")))
                .thenReturn(List.of());
        when(holidayRepository.save(any(Holiday.class))).thenAnswer(inv -> {
            Holiday saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 301L);
            return saved;
        });

        HolidayResponse response = scheduleService.addHoliday(1L, request);

        assertThat(response.id()).isEqualTo(301L);
        assertThat(response.holidayDate()).isEqualTo(date);
        assertThat(response.reason()).isEqualTo("Christmas");
    }

    @Test
    void addHolidayBlocksAndReturnsAffectedBookingsWhenConflicting() {
        LocalDate date = LocalDate.of(2026, 12, 26);
        HolidayRequest request = new HolidayRequest(date, "Staff Retreat");
        AffectedBookingSummary affected = new AffectedBookingSummary(
                601L, "Therapy", "Bob",
                Instant.parse("2026-12-26T06:00:00Z"),
                Instant.parse("2026-12-26T07:00:00Z"));

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(holidayRepository.existsByBusinessIdAndHolidayDate(20L, date)).thenReturn(false);
        when(bookingConflictChecker.findConflictsForHoliday(20L, date, ZoneId.of("Asia/Kolkata")))
                .thenReturn(List.of(affected));

        assertThatThrownBy(() -> scheduleService.addHoliday(1L, request))
                .isInstanceOf(ScheduleConflictException.class)
                .satisfies(ex -> {
                    ScheduleConflictException conflict = (ScheduleConflictException) ex;
                    assertThat(conflict.getAffectedBookings()).containsExactly(affected);
                });

        verify(holidayRepository, never()).save(any());
    }

    @Test
    void addHolidayRejectsDuplicateDate() {
        LocalDate date = LocalDate.of(2026, 12, 31);
        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(holidayRepository.existsByBusinessIdAndHolidayDate(20L, date)).thenReturn(true);

        assertThatThrownBy(() -> scheduleService.addHoliday(1L, new HolidayRequest(date, "NYE")))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void deleteHolidayDeletesOwnedHolidayAndThrowsWhenMissing() {
        Holiday holiday = new Holiday(business, LocalDate.of(2026, 12, 25), "Holiday");
        ReflectionTestUtils.setField(holiday, "id", 401L);

        when(businessService.requireOwnedBusiness(1L)).thenReturn(business);
        when(holidayRepository.findByIdAndBusinessId(401L, 20L)).thenReturn(Optional.of(holiday));
        when(holidayRepository.findByIdAndBusinessId(999L, 20L)).thenReturn(Optional.empty());

        scheduleService.deleteHoliday(1L, 401L);
        verify(holidayRepository).delete(holiday);

        assertThatThrownBy(() -> scheduleService.deleteHoliday(1L, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
