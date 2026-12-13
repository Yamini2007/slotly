package com.slotly.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.slotly.user.Role;
import com.slotly.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    private static final String SECRET = "test-only-jwt-secret-key-at-least-32-characters-long";

    @Test
    void generatesAndValidatesToken() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        User user = createUser(1L, "alice@example.com", Role.CUSTOMER);
        UserPrincipal principal = new UserPrincipal(user);

        String token = jwtService.generateToken(user);

        assertThat(jwtService.extractEmail(token)).isEqualTo("alice@example.com");
        assertThat(jwtService.isTokenValid(token, principal)).isTrue();
    }

    @Test
    void rejectsTokenForDifferentUser() {
        JwtService jwtService = new JwtService(SECRET, 60_000);
        User alice = createUser(1L, "alice@example.com", Role.CUSTOMER);
        User bob = createUser(2L, "bob@example.com", Role.OWNER);

        String token = jwtService.generateToken(alice);

        assertThat(jwtService.isTokenValid(token, new UserPrincipal(bob))).isFalse();
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwtService = new JwtService(SECRET, -1_000);
        User user = createUser(1L, "alice@example.com", Role.CUSTOMER);

        String expiredToken = jwtService.generateToken(user);

        assertThat(jwtService.isTokenValid(expiredToken, new UserPrincipal(user))).isFalse();
    }

    @Test
    void rejectsShortSecret() {
        assertThatThrownBy(() -> new JwtService("too-short", 60_000))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private User createUser(Long id, String email, Role role) {
        User user = new User("Test User", email, "$2a$10$hash", role, "UTC");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
