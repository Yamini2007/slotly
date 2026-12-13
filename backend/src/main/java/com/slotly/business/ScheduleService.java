package com.slotly.business;

import com.slotly.business.BookingConflictChecker.WorkingHoursRule;
import com.slotly.business.dto.HolidayRequest;
import com.slotly.business.dto.HolidayResponse;
import com.slotly.business.dto.WorkingHoursItemRequest;
import com.slotly.business.dto.WorkingHoursResponse;
import com.slotly.business.dto.WorkingHoursUpdateRequest;
import com.slotly.common.ConflictException;
import com.slotly.common.ResourceNotFoundException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages weekly working hours and holidays for a business.
 * Blocks updates that conflict with existing confirmed bookings instead of silently cancelling them.
 */
@Service
public class ScheduleService {

    private final BusinessService businessService;
    private final WorkingHoursRepository workingHoursRepository;
    private final HolidayRepository holidayRepository;
    private final BookingConflictChecker bookingConflictChecker;

    public ScheduleService(
            BusinessService businessService,
            WorkingHoursRepository workingHoursRepository,
            HolidayRepository holidayRepository,
            BookingConflictChecker bookingConflictChecker) {
        this.businessService = businessService;
        this.workingHoursRepository = workingHoursRepository;
        this.holidayRepository = holidayRepository;
        this.bookingConflictChecker = bookingConflictChecker;
    }

    @Transactional(readOnly = true)
    public List<WorkingHoursResponse> getWorkingHours(Long ownerId) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        return workingHoursRepository.findByBusinessIdOrderByDayOfWeekAsc(business.getId())
                .stream()
                .map(WorkingHoursResponse::from)
                .toList();
    }

    @Transactional
    public List<WorkingHoursResponse> updateWorkingHours(Long ownerId, WorkingHoursUpdateRequest request) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        validateWorkingHoursInput(request.days());

        List<WorkingHours> existing = workingHoursRepository.findByBusinessIdOrderByDayOfWeekAsc(business.getId());
        Map<Short, WorkingHours> byDay = new HashMap<>();
        for (WorkingHours wh : existing) {
            byDay.put(wh.getDayOfWeek(), wh);
        }

        // Build the candidate 7-day schedule before saving so we can check all affected bookings first
        Map<Short, WorkingHoursItemRequest> requestedByDay = new HashMap<>();
        for (WorkingHoursItemRequest item : request.days()) {
            requestedByDay.put(item.dayOfWeek(), item);
        }

        List<WorkingHoursRule> candidateRules = new ArrayList<>();
        for (short day = 1; day <= 7; day++) {
            WorkingHoursItemRequest reqItem = requestedByDay.get(day);
            if (reqItem != null) {
                candidateRules.add(new WorkingHoursRule(
                        day, reqItem.startTime(), reqItem.endTime(), reqItem.closed()));
            } else if (byDay.containsKey(day)) {
                WorkingHours cur = byDay.get(day);
                candidateRules.add(new WorkingHoursRule(
                        day, cur.getStartTime(), cur.getEndTime(), cur.isClosed()));
            }
        }

        ZoneId businessZone = ZoneId.of(business.getTimeZone());
        List<AffectedBookingSummary> conflicts = bookingConflictChecker
                .findConflictsForWorkingHours(business.getId(), candidateRules, businessZone);
        if (!conflicts.isEmpty()) {
            throw new ScheduleConflictException(
                    "Cannot update working hours because " + conflicts.size()
                            + " existing booking(s) fall outside the new hours",
                    conflicts);
        }

        for (WorkingHoursItemRequest item : request.days()) {
            WorkingHours entity = byDay.get(item.dayOfWeek());
            if (entity == null) {
                entity = new WorkingHours(
                        business, item.dayOfWeek(), item.startTime(), item.endTime(), item.closed());
            } else {
                entity.update(item.startTime(), item.endTime(), item.closed());
            }
            workingHoursRepository.save(entity);
        }

        return workingHoursRepository.findByBusinessIdOrderByDayOfWeekAsc(business.getId())
                .stream()
                .map(WorkingHoursResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<HolidayResponse> listHolidays(Long ownerId) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        return holidayRepository.findByBusinessIdOrderByHolidayDateAsc(business.getId())
                .stream()
                .map(HolidayResponse::from)
                .toList();
    }

    @Transactional
    public HolidayResponse addHoliday(Long ownerId, HolidayRequest request) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        if (holidayRepository.existsByBusinessIdAndHolidayDate(business.getId(), request.holidayDate())) {
            throw new ConflictException("Holiday already exists for date " + request.holidayDate());
        }

        ZoneId businessZone = ZoneId.of(business.getTimeZone());
        List<AffectedBookingSummary> conflicts = bookingConflictChecker
                .findConflictsForHoliday(business.getId(), request.holidayDate(), businessZone);
        if (!conflicts.isEmpty()) {
            throw new ScheduleConflictException(
                    "Cannot add holiday on " + request.holidayDate() + " because "
                            + conflicts.size() + " existing booking(s) are scheduled on that date",
                    conflicts);
        }

        String reason = (request.reason() == null || request.reason().isBlank())
                ? null : request.reason().trim();
        Holiday saved = holidayRepository.save(new Holiday(business, request.holidayDate(), reason));
        return HolidayResponse.from(saved);
    }

    @Transactional
    public void deleteHoliday(Long ownerId, Long holidayId) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        Holiday holiday = holidayRepository.findByIdAndBusinessId(holidayId, business.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Holiday not found: " + holidayId));
        holidayRepository.delete(holiday);
    }

    private void validateWorkingHoursInput(List<WorkingHoursItemRequest> days) {
        Set<Short> seen = new HashSet<>();
        for (WorkingHoursItemRequest day : days) {
            if (!seen.add(day.dayOfWeek())) {
                throw new IllegalArgumentException("Duplicate dayOfWeek in request: " + day.dayOfWeek());
            }
            if (!day.closed()) {
                if (day.startTime() == null || day.endTime() == null) {
                    throw new IllegalArgumentException(
                            "startTime and endTime are required when day " + day.dayOfWeek() + " is open");
                }
                if (!day.startTime().isBefore(day.endTime())) {
                    throw new IllegalArgumentException(
                            "startTime must be before endTime for day " + day.dayOfWeek());
                }
            }
        }
    }
}
