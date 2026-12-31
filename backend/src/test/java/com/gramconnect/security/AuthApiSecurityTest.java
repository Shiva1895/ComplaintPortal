package com.gramconnect.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gramconnect.config.SecurityConfig;
import com.gramconnect.controller.AuthController;
import com.gramconnect.controller.HealthController;
import com.gramconnect.controller.demo.RoleCheckController;
import com.gramconnect.domain.entity.User;
import com.gramconnect.domain.enums.Role;
import com.gramconnect.dto.auth.RegisterRequest;
import com.gramconnect.exception.GlobalExceptionHandler;
import com.gramconnect.repository.UserRepository;
import com.gramconnect.service.AuthService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@WebMvcTest(controllers = { AuthController.class, HealthController.class, RoleCheckController.class })
@AutoConfigureMockMvc(addFilters = true)
@Import({ SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class,
        RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class, AuthService.class })
@TestPropertySource(properties = {
        "app.jwt.secret=phase3-test-secret-at-least-32-chars-long",
        "app.jwt.expiration-ms=3600000"
})
class AuthApiSecurityTest {

    private static final String SECRET = "phase3-test-secret-at-least-32-chars-long";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockBean
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
    }

    @Test
    void publicHealthEndpointReturnsUp() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void registerCreatesCitizenAndNeverExposesPasswordFields() throws Exception {
        when(userRepository.existsByEmail("rahul@example.com")).thenReturn(false);
        when(userRepository.existsByPhone("9876543210")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(10L);
            user.setCreatedAt(OffsetDateTime.now());
            return user;
        });

        RegisterRequest request = validRegisterRequest();

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Rahul Kumar\",\"email\":\" RAHUL@example.com \",\"phone\":\"+91 9876543210\","
                        + "\"password\":\"SecurePass123!\",\"confirmPassword\":\"SecurePass123!\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("rahul@example.com"))
                .andExpect(jsonPath("$.phone").value("9876543210"))
                .andExpect(jsonPath("$.role").value("CITIZEN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.confirmPassword").doesNotExist());
    }

    @Test
    void registerRejectsInvalidInputAndPasswordMismatch() throws Exception {
        RegisterRequest request = validRegisterRequest();
        request.setEmail("not-an-email");
        request.setPassword("short");
        request.setConfirmPassword("different");

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    void registerRejectsDuplicateEmailWithConflict() throws Exception {
        when(userRepository.existsByEmail("rahul@example.com")).thenReturn(true);

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validRegisterRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void loginReturnsTokenWithoutSensitiveUserFields() throws Exception {
        User citizen = user(42L, "rahul@example.com", "SecurePass123!", Role.CITIZEN, true);
        when(userRepository.findByEmail("rahul@example.com")).thenReturn(Optional.of(citizen));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\" RAHUL@example.com \",\"password\":\"SecurePass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.role").value("CITIZEN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());
    }

    @Test
    void loginRejectsInvalidCredentialsSafely() throws Exception {
        when(userRepository.findByEmail("rahul@example.com")).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"rahul@example.com\",\"password\":\"SecurePass123!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401Json() throws Exception {
        mockMvc.perform(get("/api/citizen/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    void invalidTokenReturns401Json() throws Exception {
        mockMvc.perform(get("/api/citizen/me")
                .header("Authorization", "Bearer not-a-real-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    void expiredTokenReturns401Json() throws Exception {
        User citizen = user(42L, "rahul@example.com", "SecurePass123!", Role.CITIZEN, true);
        String expired = expiredTokenFor(citizen);

        mockMvc.perform(get("/api/citizen/me")
                .header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    void validCitizenTokenAllowsCitizenRoleAndForbidsStaffAdmin() throws Exception {
        User citizen = user(42L, "rahul@example.com", "SecurePass123!", Role.CITIZEN, true);
        when(userRepository.findById(42L)).thenReturn(Optional.of(citizen));
        String token = jwtService.generateToken(citizen);

        mockMvc.perform(get("/api/citizen/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").value("CITIZEN"));

        mockMvc.perform(get("/api/staff/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"));

        mockMvc.perform(get("/api/admin/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void validStaffTokenAllowsStaffRoleAndForbidsOthers() throws Exception {
        User staff = user(43L, "staff@example.com", "SecurePass123!", Role.STAFF, true);
        when(userRepository.findById(43L)).thenReturn(Optional.of(staff));
        String token = jwtService.generateToken(staff);

        mockMvc.perform(get("/api/staff/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").value("STAFF"));

        mockMvc.perform(get("/api/citizen/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void validAdminTokenAllowsAdminRoleAndForbidsCitizenStaff() throws Exception {
        User admin = user(44L, "admin@example.com", "SecurePass123!", Role.ADMIN, true);
        when(userRepository.findById(44L)).thenReturn(Optional.of(admin));
        String token = jwtService.generateToken(admin);

        mockMvc.perform(get("/api/admin/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").value("ADMIN"));

        mockMvc.perform(get("/api/citizen/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/staff/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void inactiveUserTokenIsNotAccepted() throws Exception {
        User inactive = user(45L, "inactive@example.com", "SecurePass123!", Role.CITIZEN, false);
        when(userRepository.findById(45L)).thenReturn(Optional.of(inactive));
        String token = jwtService.generateToken(inactive);

        mockMvc.perform(get("/api/citizen/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenRoleMismatchWithDatabaseRoleIsNotAccepted() throws Exception {
        User citizen = user(46L, "citizen@example.com", "SecurePass123!", Role.CITIZEN, true);
        when(userRepository.findById(46L)).thenReturn(Optional.of(citizen));
        String forgedRoleToken = tokenWithRole(46L, "ADMIN");

        mockMvc.perform(get("/api/admin/me").header("Authorization", "Bearer " + forgedRoleToken))
                .andExpect(status().isUnauthorized());
    }

    private RegisterRequest validRegisterRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Rahul Kumar");
        request.setEmail("rahul@example.com");
        request.setPhone("9876543210");
        request.setPassword("SecurePass123!");
        request.setConfirmPassword("SecurePass123!");
        return request;
    }

    private User user(Long id, String email, String rawPassword, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test User");
        user.setEmail(email);
        user.setPhone("9876543210");
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setActive(active);
        return user;
    }

    private String expiredTokenFor(User user) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .issuedAt(new Date(System.currentTimeMillis() - 20000))
                .expiration(new Date(System.currentTimeMillis() - 10000))
                .signWith(key)
                .compact();
    }

    private String tokenWithRole(Long userId, String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", "citizen@example.com")
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(key)
                .compact();
    }
}
