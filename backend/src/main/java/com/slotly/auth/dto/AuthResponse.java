package com.slotly.auth.dto;

/**
 * Authentication response returned on register and login containing a Bearer JWT.
 */
public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UserResponse user
) {
}
