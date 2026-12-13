package com.slotly.business.dto;

import com.slotly.business.ServiceOffering;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Service offering response DTO.
 */
public record ServiceResponse(
        Long id,
        Long businessId,
        String name,
        String description,
        int durationMinutes,
        BigDecimal price,
        boolean active,
        Instant createdAt
) {
    public static ServiceResponse from(ServiceOffering s) {
        return new ServiceResponse(
                s.getId(),
                s.getBusiness().getId(),
                s.getName(),
                s.getDescription(),
                s.getDurationMinutes(),
                s.getPrice(),
                s.isActive(),
                s.getCreatedAt()
        );
    }
}
