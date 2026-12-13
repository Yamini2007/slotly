package com.slotly.business;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Data access for Business profiles and public paginated search.
 */
public interface BusinessRepository extends JpaRepository<Business, Long> {

    Optional<Business> findByOwnerId(Long ownerId);

    boolean existsByOwnerId(Long ownerId);

    @Query("""
            SELECT b FROM Business b
            WHERE (LOWER(b.name) LIKE :queryPattern
                   OR LOWER(b.category) LIKE :queryPattern
                   OR LOWER(COALESCE(b.description, '')) LIKE :queryPattern)
              AND LOWER(b.city) LIKE :cityPattern
            """)
    Page<Business> search(
            @Param("queryPattern") String queryPattern,
            @Param("cityPattern") String cityPattern,
            Pageable pageable
    );
}
