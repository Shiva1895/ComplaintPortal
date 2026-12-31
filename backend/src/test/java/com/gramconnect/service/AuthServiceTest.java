package com.gramconnect.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.gramconnect.domain.entity.User;
import com.gramconnect.domain.enums.Role;
import com.gramconnect.dto.auth.LoginRequest;
import com.gramconnect.dto.auth.LoginResponse;
import com.gramconnect.dto.auth.RegisterRequest;
import com.gramconnect.dto.auth.RegisterResponse;
import com.gramconnect.exception.BadRequestException;
import com.gramconnect.exception.ConflictException;
import com.gramconnect.exception.UnauthorizedException;
import com.gramconnect.repository.UserRepository;
import com.gramconnect.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String SECRET = "phase3-test-secret-at-least-32-chars-long";

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(SECRET, 3600000);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void registersCitizenWithNormalizedEmailPhoneAndHashedPassword() {
        RegisterRequest request = registerRequest("  Rahul Kumar ", "  RAHUL@Example.COM ", "+91 9876543210");

        when(userRepository.existsByEmail("rahul@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(10L);
            saved.setCreatedAt(OffsetDateTime.now());
            return saved;
        });

        RegisterResponse response = authService.register(request);

        assertEquals(10L, response.getId());
        assertEquals("Rahul Kumar", response.getFullName());
        assertEquals("rahul@example.com", response.getEmail());
        assertEquals("9876543210", response.getPhone());
        assertEquals("CITIZEN", response.getRole());
        assertTrue(response.isActive());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User persisted = captor.getValue();
        assertEquals(Role.CITIZEN, persisted.getRole());
        assertNotEquals("SecurePass123!", persisted.getPasswordHash());
        assertTrue(persisted.getPasswordHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches("SecurePass123!", persisted.getPasswordHash()));
    }

    @Test
    void rejectsDuplicateEmail() {
        RegisterRequest request = registerRequest("Rahul", "rahul@example.com", "9876543210");
        when(userRepository.existsByEmail("rahul@example.com")).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsDuplicatePhone() {
        RegisterRequest request = registerRequest("Rahul", "rahul@example.com", "9876543210");
        when(userRepository.existsByEmail("rahul@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void rejectsPasswordMismatch() {
        RegisterRequest request = registerRequest("Rahul", "rahul@example.com", "9876543210");
        request.setConfirmPassword("DifferentPass123!");

        assertThrows(BadRequestException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginReturnsJwtAndSafeUserSummary() {
        User storedUser = activeUser("rahul@example.com", "SecurePass123!", Role.CITIZEN);
        when(userRepository.findByEmail("rahul@example.com")).thenReturn(Optional.of(storedUser));

        LoginRequest request = new LoginRequest();
        request.setEmail("  RAHUL@example.com ");
        request.setPassword("SecurePass123!");

        LoginResponse response = authService.login(request);

        assertEquals("Bearer", response.getTokenType());
        assertEquals(3600000, response.getExpiresInMs());
        assertEquals("CITIZEN", response.getUser().getRole());
        assertTrue(jwtService.isTokenValid(response.getToken()));
        assertEquals(42L, jwtService.extractUserId(response.getToken()));
    }

    @Test
    void loginRejectsIncorrectPasswordWithGenericMessage() {
        User storedUser = activeUser("rahul@example.com", "SecurePass123!", Role.CITIZEN);
        when(userRepository.findByEmail("rahul@example.com")).thenReturn(Optional.of(storedUser));

        LoginRequest request = loginRequest("rahul@example.com", "WrongPass123!");

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () -> authService.login(request));
        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void loginRejectsUnknownEmailWithSameGenericMessage() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        LoginRequest request = loginRequest("unknown@example.com", "SecurePass123!");

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () -> authService.login(request));
        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void loginRejectsInactiveUser() {
        User inactive = activeUser("rahul@example.com", "SecurePass123!", Role.CITIZEN);
        inactive.setActive(false);
        when(userRepository.findByEmail("rahul@example.com")).thenReturn(Optional.of(inactive));

        LoginRequest request = loginRequest("rahul@example.com", "SecurePass123!");

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
    }

    private RegisterRequest registerRequest(String fullName, String email, String phone) {
        RegisterRequest request = new RegisterRequest();
        request.setFullName(fullName);
        request.setEmail(email);
        request.setPhone(phone);
        request.setPassword("SecurePass123!");
        request.setConfirmPassword("SecurePass123!");
        return request;
    }

    private LoginRequest loginRequest(String email, String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private User activeUser(String email, String rawPassword, Role role) {
        User user = new User();
        user.setId(42L);
        user.setFullName("Rahul Kumar");
        user.setEmail(email);
        user.setPhone("9876543210");
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setActive(true);
        return user;
    }
}
