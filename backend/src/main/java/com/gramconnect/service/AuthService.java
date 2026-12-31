package com.gramconnect.service;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String fullName = safeTrim(request.getFullName());
        String email = normalizeEmail(request.getEmail());
        String phone = normalizePhone(request.getPhone());

        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Password and confirm password do not match");
        }
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Email is already registered");
        }
        if (userRepository.existsByPhone(phone)) {
            throw new ConflictException("Phone number is already registered");
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.CITIZEN); // Client cannot choose role.
        user.setActive(true);

        User saved = userRepository.save(user);
        return new RegisterResponse(
                saved.getId(),
                saved.getFullName(),
                saved.getEmail(),
                saved.getPhone(),
                saved.getRole().name(),
                saved.isActive(),
                saved.getCreatedAt());
    }

    public LoginResponse login(LoginRequest request) {
        String email = normalizeEmail(request.getEmail());
        String genericMessage = "Invalid email or password";

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException(genericMessage));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException(genericMessage);
        }
        if (!user.isActive()) {
            throw new UnauthorizedException("Account is inactive. Please contact the administrator.");
        }

        String token = jwtService.generateToken(user);
        return new LoginResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                new LoginResponse.UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getRole().name()));
    }

    private String normalizeEmail(String email) {
        return safeTrim(email).toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {
        String trimmed = safeTrim(phone).replaceAll("[\\s\\-]", "");
        if (trimmed.startsWith("+91")) {
            return trimmed.substring(3);
        }
        if (trimmed.startsWith("91") && trimmed.length() == 12) {
            return trimmed.substring(2);
        }
        return trimmed;
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }
}
