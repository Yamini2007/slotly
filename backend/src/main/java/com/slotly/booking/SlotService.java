package com.slotly.booking;

import com.slotly.booking.dto.SlotResponse;
import com.slotly.business.Business;
import com.slotly.business.BusinessRepository;
import com.slotly.business.HolidayRepository;
import com.slotly.business.ServiceOffering;
import com.slotly.business.ServiceOfferingRepository;
import com.slotly.business.WorkingHours;
import com.slotly.business.WorkingHoursRepository;
import com.slotly.common.ConflictException;
import com.slotly.common.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SlotService {

    static final List<BookingStatus> BLOCKING_STATUSES =
            List.of(BookingStatus.CONFIRMED, BookingStatus.COMPLETED);

    private final BusinessRepository businessRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final WorkingHoursRepository workingHoursRepository;
    private final HolidayRepository holidayRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    @Autowired
    public SlotService(
            BusinessRepository businessRepository,
            ServiceOfferingRepository serviceRepository,
            WorkingHoursRepository workingHoursRepository,
            HolidayRepository holidayRepository,
            BookingRepository bookingRepository) {
        this(businessRepository, serviceRepository, workingHoursRepository,
                holidayRepository, bookingRepository, Clock.systemUTC());
    }

    SlotService(
            BusinessRepository businessRepository,
            ServiceOfferingRepository serviceRepository,
            WorkingHoursRepository workingHoursRepository,
            HolidayRepository holidayRepository,
            BookingRepository bookingRepository,
            Clock clock) {
        this.businessRepository = businessRepository;
        this.serviceRepository = serviceRepository;
        this.workingHoursRepository = workingHoursRepository;
        this.holidayRepository = holidayRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableSlots(Long businessId, Long serviceId, LocalDate date) {
        Business business = businessRepository.findById(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + businessId));
        ServiceOffering service = serviceRepository.findByIdAndBusinessId(serviceId, businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found: " + serviceId));

        if (!service.isActive()) {
            throw new IllegalArgumentException("Selected service is not currently active");
        }

        if (holidayRepository.existsByBusinessIdAndHolidayDate(businessId, date)) {
            return List.of();
        }

        short dayOfWeek = (short) date.getDayOfWeek().getValue();
        WorkingHours wh = workingHoursRepository.findByBusinessIdAndDayOfWeek(businessId, dayOfWeek)
                .orElse(null);
        if (wh == null || wh.isClosed() || wh.getStartTime() == null || wh.getEndTime() == null) {
            return List.of();
        }

        ZoneId businessZone = ZoneId.of(business.getTimeZone());
        ZonedDateTime windowStart = date.atTime(wh.getStartTime()).atZone(businessZone);
        ZonedDateTime windowEnd = date.atTime(wh.getEndTime()).atZone(businessZone);

        Instant rangeStart = windowStart.toInstant();
        Instant rangeEnd = windowEnd.toInstant();
        List<Booking> existing = bookingRepository
                .findByBusinessIdAndStatusInAndStartTimeLessThanAndEndTimeGreaterThanOrderByStartTimeAsc(
                        businessId, BLOCKING_STATUSES, rangeEnd, rangeStart);

        Instant now = Instant.now(clock);
        int duration = service.getDurationMinutes();
        List<SlotResponse> slots = new ArrayList<>();

        ZonedDateTime cursor = windowStart;
        while (!cursor.plusMinutes(duration).isAfter(windowEnd)) {
            Instant slotStart = cursor.toInstant();
            Instant slotEnd = cursor.plusMinutes(duration).toInstant();
            if (!slotStart.isBefore(now) && !overlapsAny(slotStart, slotEnd, existing)) {
                slots.add(new SlotResponse(slotStart, slotEnd));
            }
            cursor = cursor.plusMinutes(duration);
        }

        return slots;
    }

    public void validateWithinBusinessSchedule(Business business, Instant startTime, Instant endTime) {
        Instant now = Instant.now(clock);
        if (startTime.isBefore(now)) {
            throw new IllegalArgumentException("Booking start time must be in the future");
        }

        ZoneId businessZone = ZoneId.of(business.getTimeZone());
        ZonedDateTime localStart = startTime.atZone(businessZone);
        ZonedDateTime localEnd = endTime.atZone(businessZone);
        LocalDate localDate = localStart.toLocalDate();

        if (!localDate.equals(localEnd.toLocalDate())) {
            throw new IllegalArgumentException("Booking cannot cross midnight in business time zone");
        }

        if (holidayRepository.existsByBusinessIdAndHolidayDate(business.getId(), localDate)) {
            throw new ConflictException("Business is closed for a holiday on " + localDate);
        }

        short dayOfWeek = (short) localDate.getDayOfWeek().getValue();
        WorkingHours wh = workingHoursRepository.findByBusinessIdAndDayOfWeek(business.getId(), dayOfWeek)
                .orElseThrow(() -> new ConflictException("Business has no working hours configured for that day"));

        if (wh.isClosed() || wh.getStartTime() == null || wh.getEndTime() == null) {
            throw new ConflictException("Business is closed on " + localStart.getDayOfWeek());
        }

        if (localStart.toLocalTime().isBefore(wh.getStartTime())
                || localEnd.toLocalTime().isAfter(wh.getEndTime())) {
            throw new ConflictException("Requested time falls outside business working hours");
        }
    }

    private boolean overlapsAny(Instant slotStart, Instant slotEnd, List<Booking> existing) {
        for (Booking booking : existing) {
            if (booking.getStartTime().isBefore(slotEnd) && booking.getEndTime().isAfter(slotStart)) {
                return true;
            }
        }
        return false;
    }
}
