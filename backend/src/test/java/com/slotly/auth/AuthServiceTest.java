package com.slotly.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.slotly.auth.dto.AuthResponse;
import com.slotly.auth.dto.LoginRequest;
import com.slotly.auth.dto.RegisterRequest;
import com.slotly.common.ConflictException;
import com.slotly.security.JwtService;
import com.slotly.security.UserPrincipal;
import com.slotly.user.Role;
import com.slotly.user.User;
import com.slotly.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerHashesPasswordNormalizesEmailAndReturnsJwt() {
        RegisterRequest request = new RegisterRequest(
                "Alice", "  Alice@Example.com ", "StrongPass123", Role.CUSTOMER, "Asia/Kolkata");

        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("$2a$10$encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", 10L);
            return u;
        });
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");
        when(jwtService.getExpirationMs()).thenReturn(3600000L);

        AuthResponse response = authService.register(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("alice@example.com");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("$2a$10$encoded");
        assertThat(captor.getValue().getTimeZone()).isEqualTo("Asia/Kolkata");
        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.user().role()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    void registerRejectsDuplicateEmail() {
        RegisterRequest request = new RegisterRequest(
                "Alice", "alice@example.com", "StrongPass123", Role.CUSTOMER, "UTC");
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void registerRejectsInvalidTimeZone() {
        RegisterRequest request = new RegisterRequest(
                "Alice", "alice@example.com", "StrongPass123", Role.CUSTOMER, "Mars/Phobos");
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid IANA time zone");
    }

    @Test
    void loginAuthenticatesAndReturnsToken() {
        User user = new User("Owner", "owner@example.com", "$2a$10$encoded", Role.OWNER, "UTC");
        ReflectionTestUtils.setField(user, "id", 5L);
        Authentication auth = new UsernamePasswordAuthenticationToken(new UserPrincipal(user), null);

        when(authenticationManager.authenticate(any())).thenReturn(auth);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("owner-jwt");
        when(jwtService.getExpirationMs()).thenReturn(3600000L);

        AuthResponse response = authService.login(new LoginRequest("OWNER@Example.com", "StrongPass123"));

        assertThat(response.token()).isEqualTo("owner-jwt");
        assertThat(response.user().email()).isEqualTo("owner@example.com");
    }
}
