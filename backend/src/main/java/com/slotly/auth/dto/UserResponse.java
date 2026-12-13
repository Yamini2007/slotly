package com.slotly.auth.dto;

import com.slotly.user.Role;
import com.slotly.user.User;
import java.time.Instant;

/**
 * Safe public user representation (never exposes password hashes).
 */
public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        String timeZone,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getTimeZone(),
                user.getCreatedAt()
        );
    }
}
