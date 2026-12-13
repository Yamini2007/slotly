package com.slotly.business.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for creating or updating an owner's business profile.
 */
public record BusinessRequest(
        @NotBlank(message = "Business name is required")
        @Size(max = 120, message = "Business name must be at most 120 characters")
        String name,

        @NotBlank(message = "Category is required")
        @Size(max = 60, message = "Category must be at most 60 characters")
        String category,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        @NotBlank(message = "City is required")
        @Size(max = 80, message = "City must be at most 80 characters")
        String city,

        @Size(max = 200, message = "Address must be at most 200 characters")
        String address,

        @NotBlank(message = "Time zone is required")
        @Size(max = 64, message = "Time zone must be at most 64 characters")
        String timeZone
) {
}
