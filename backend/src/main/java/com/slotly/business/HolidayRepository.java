package com.slotly.business;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for business holidays.
 */
public interface HolidayRepository extends JpaRepository<Holiday, Long> {

    List<Holiday> findByBusinessIdOrderByHolidayDateAsc(Long businessId);

    Optional<Holiday> findByIdAndBusinessId(Long id, Long businessId);

    boolean existsByBusinessIdAndHolidayDate(Long businessId, LocalDate holidayDate);
}
