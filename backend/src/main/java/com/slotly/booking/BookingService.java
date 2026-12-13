package com.slotly.booking;

import com.slotly.booking.dto.BookingResponse;
import com.slotly.booking.dto.CreateBookingRequest;
import com.slotly.booking.dto.RescheduleBookingRequest;
import com.slotly.business.Business;
import com.slotly.business.BusinessRepository;
import com.slotly.business.BusinessService;
import com.slotly.business.ServiceOffering;
import com.slotly.business.ServiceOfferingRepository;
import com.slotly.common.ConflictException;
import com.slotly.common.PagedResponse;
import com.slotly.common.ResourceNotFoundException;
import com.slotly.user.User;
import com.slotly.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final BusinessRepository businessRepository;
    private final ServiceOfferingRepository serviceRepository;
    private final UserRepository userRepository;
    private final BusinessService businessService;
    private final SlotService slotService;
    private final BookingNotificationService notificationService;

    public BookingService(
            BookingRepository bookingRepository,
            BusinessRepository businessRepository,
            ServiceOfferingRepository serviceRepository,
            UserRepository userRepository,
            BusinessService businessService,
            SlotService slotService,
            BookingNotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.businessRepository = businessRepository;
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
        this.businessService = businessService;
        this.slotService = slotService;
        this.notificationService = notificationService;
    }

    @Transactional
    public BookingResponse createBooking(Long customerId, CreateBookingRequest request) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer account not found"));
        Business business = businessRepository.findById(request.businessId())
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + request.businessId()));
        ServiceOffering service = serviceRepository.findByIdAndBusinessId(
                        request.serviceId(), request.businessId())
                .orElseThrow(() -> new ResourceNotFoundException("Service not found: " + request.serviceId()));

        if (!service.isActive()) {
            throw new IllegalArgumentException("Selected service is not currently active");
        }

        Instant startTime = request.startTime();
        Instant endTime = startTime.plus(service.getDurationMinutes(), ChronoUnit.MINUTES);
        slotService.validateWithinBusinessSchedule(business, startTime, endTime);

        if (bookingRepository.existsOverlapping(
                business.getId(), SlotService.BLOCKING_STATUSES, startTime, endTime)) {
            throw new ConflictException("Selected time slot is already booked");
        }

        Booking booking = new Booking(
                business,
                service,
                customer,
                startTime,
                endTime,
                trimOrNull(request.notes())
        );

        Booking saved = saveWithOverlapGuard(booking);
        notificationService.sendBookingConfirmation(saved);
        return BookingResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookingResponse> listCustomerBookings(
            Long customerId, BookingStatus status, Pageable pageable) {
        Page<Booking> page = (status == null)
                ? bookingRepository.findByCustomerIdOrderByStartTimeDesc(customerId, pageable)
                : bookingRepository.findByCustomerIdAndStatusOrderByStartTimeDesc(customerId, status, pageable);
        return PagedResponse.from(page, BookingResponse::from);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookingResponse> listOwnerBookings(
            Long ownerId, BookingStatus status, Pageable pageable) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        Page<Booking> page = (status == null)
                ? bookingRepository.findByBusinessIdOrderByStartTimeDesc(business.getId(), pageable)
                : bookingRepository.findByBusinessIdAndStatusOrderByStartTimeDesc(business.getId(), status, pageable);
        return PagedResponse.from(page, BookingResponse::from);
    }

    @Transactional
    public BookingResponse cancelBooking(Long actorId, Long bookingId) {
        Booking booking = bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        boolean isCustomer = booking.getCustomer().getId().equals(actorId);
        boolean isOwner = booking.getBusiness().getOwner().getId().equals(actorId);
        if (!isCustomer && !isOwner) {
            throw new AccessDeniedException("You do not have permission to cancel this booking");
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new ConflictException("Only confirmed bookings can be cancelled");
        }

        booking.cancel();
        Booking saved = bookingRepository.save(booking);
        notificationService.sendBookingCancelled(saved);
        return BookingResponse.from(saved);
    }

    @Transactional
    public BookingResponse rescheduleBooking(
            Long customerId, Long bookingId, RescheduleBookingRequest request) {
        Booking booking = bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (!booking.getCustomer().getId().equals(customerId)) {
            throw new AccessDeniedException("You do not have permission to reschedule this booking");
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new ConflictException("Only confirmed bookings can be rescheduled");
        }

        Instant newStart = request.newStartTime();
        Instant newEnd = newStart.plus(booking.getService().getDurationMinutes(), ChronoUnit.MINUTES);
        slotService.validateWithinBusinessSchedule(booking.getBusiness(), newStart, newEnd);

        if (bookingRepository.existsOverlappingExcluding(
                booking.getBusiness().getId(), booking.getId(), SlotService.BLOCKING_STATUSES, newStart, newEnd)) {
            throw new ConflictException("Selected time slot is already booked");
        }

        booking.reschedule(newStart, newEnd);
        Booking saved = saveWithOverlapGuard(booking);
        notificationService.sendBookingRescheduled(saved);
        return BookingResponse.from(saved);
    }

    @Transactional
    public BookingResponse completeBooking(Long ownerId, Long bookingId) {
        Business business = businessService.requireOwnedBusiness(ownerId);
        Booking booking = bookingRepository.findWithDetailsById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingId));

        if (!booking.getBusiness().getId().equals(business.getId())) {
            throw new AccessDeniedException("You do not have permission to complete this booking");
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new ConflictException("Only confirmed bookings can be marked completed");
        }

        booking.complete();
        return BookingResponse.from(bookingRepository.save(booking));
    }

    private Booking saveWithOverlapGuard(Booking booking) {
        try {
            return bookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Selected time slot is already booked");
        }
    }

    private String trimOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
