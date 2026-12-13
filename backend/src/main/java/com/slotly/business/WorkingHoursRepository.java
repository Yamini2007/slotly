package com.slotly.business;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for a business's weekly working hours.
 */
public interface WorkingHoursRepository extends JpaRepository<WorkingHours, Long> {

    List<WorkingHours> findByBusinessIdOrderByDayOfWeekAsc(Long businessId);

    Optional<WorkingHours> findByBusinessIdAndDayOfWeek(Long businessId, short dayOfWeek);
}
