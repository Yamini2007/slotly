package com.slotly.business;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for business service offerings.
 */
public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, Long> {

    List<ServiceOffering> findByBusinessIdOrderByIdAsc(Long businessId);

    List<ServiceOffering> findByBusinessIdAndActiveTrueOrderByIdAsc(Long businessId);

    Optional<ServiceOffering> findByIdAndBusinessId(Long id, Long businessId);
}
