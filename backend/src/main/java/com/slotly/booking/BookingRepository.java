package com.slotly.booking;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    boolean existsByServiceId(Long serviceId);

    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
            WHERE b.business.id = :businessId
              AND b.status IN :statuses
              AND b.startTime < :endTime
              AND b.endTime > :startTime
            """)
    boolean existsOverlapping(
            @Param("businessId") Long businessId,
            @Param("statuses") Collection<BookingStatus> statuses,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
            WHERE b.business.id = :businessId
              AND b.id <> :excludeBookingId
              AND b.status IN :statuses
              AND b.startTime < :endTime
              AND b.endTime > :startTime
            """)
    boolean existsOverlappingExcluding(
            @Param("businessId") Long businessId,
            @Param("excludeBookingId") Long excludeBookingId,
            @Param("statuses") Collection<BookingStatus> statuses,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    List<Booking> findByBusinessIdAndStatusInAndStartTimeLessThanAndEndTimeGreaterThanOrderByStartTimeAsc(
            Long businessId,
            Collection<BookingStatus> statuses,
            Instant rangeEnd,
            Instant rangeStart
    );

    @EntityGraph(attributePaths = {"business", "service", "customer"})
    List<Booking> findByBusinessIdAndStatusAndStartTimeLessThanAndEndTimeGreaterThanOrderByStartTimeAsc(
            Long businessId,
            BookingStatus status,
            Instant rangeEnd,
            Instant rangeStart
    );

    @EntityGraph(attributePaths = {"business", "service", "customer"})
    List<Booking> findByBusinessIdAndStatusAndEndTimeAfterOrderByStartTimeAsc(
            Long businessId,
            BookingStatus status,
            Instant after
    );

    @EntityGraph(attributePaths = {"business", "service", "customer"})
    Page<Booking> findByCustomerIdOrderByStartTimeDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"business", "service", "customer"})
    Page<Booking> findByCustomerIdAndStatusOrderByStartTimeDesc(
            Long customerId, BookingStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"business", "service", "customer"})
    Page<Booking> findByBusinessIdOrderByStartTimeDesc(Long businessId, Pageable pageable);

    @EntityGraph(attributePaths = {"business", "service", "customer"})
    Page<Booking> findByBusinessIdAndStatusOrderByStartTimeDesc(
            Long businessId, BookingStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"business", "business.owner", "service", "customer"})
    Optional<Booking> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"business", "service", "customer"})
    List<Booking> findByStatusAndReminderSentFalseAndStartTimeBetween(
            BookingStatus status, Instant from, Instant to);
}
