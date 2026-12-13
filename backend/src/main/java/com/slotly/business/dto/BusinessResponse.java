package com.slotly.business.dto;

import com.slotly.business.Business;
import java.time.Instant;

/**
 * Business profile summary returned in search results and owner endpoints.
 */
public record BusinessResponse(
        Long id,
        Long ownerId,
        String name,
        String category,
        String description,
        String city,
        String address,
        String timeZone,
        Instant createdAt
) {
    public static BusinessResponse from(Business b) {
        return new BusinessResponse(
                b.getId(),
                b.getOwner().getId(),
                b.getName(),
                b.getCategory(),
                b.getDescription(),
                b.getCity(),
                b.getAddress(),
                b.getTimeZone(),
                b.getCreatedAt()
        );
    }
}
