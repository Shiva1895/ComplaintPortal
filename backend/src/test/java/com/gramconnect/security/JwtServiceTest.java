package com.gramconnect.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;

import com.gramconnect.domain.entity.User;
import com.gramconnect.domain.enums.Role;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

class JwtServiceTest {

    private static final String SECRET = "phase3-test-secret-at-least-32-chars-long";

    @Test
    void generatesValidTokenWithUserClaims() {
        JwtService jwtService = new JwtService(SECRET, 3600000);
        User user = sampleUser();

        String token = jwtService.generateToken(user);

        assertTrue(jwtService.isTokenValid(token));
        assertEquals(42L, jwtService.extractUserId(token));
        assertEquals("CITIZEN", jwtService.extractRole(token));
        assertEquals(3600000, jwtService.getExpirationMs());
    }

    @Test
    void rejectsExpiredToken() {
        JwtService jwtService = new JwtService(SECRET, 3600000);
        String expiredToken = tokenWithExpiry(SECRET, new Date(System.currentTimeMillis() - 10000));

        assertFalse(jwtService.isTokenValid(expiredToken));
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        JwtService jwtService = new JwtService(SECRET, 3600000);
        String otherSecretToken = tokenWithExpiry("another-test-secret-at-least-32-chars-long",
                new Date(System.currentTimeMillis() + 3600000));

        assertFalse(jwtService.isTokenValid(otherSecretToken));
    }

    @Test
    void rejectsMalformedToken() {
        JwtService jwtService = new JwtService(SECRET, 3600000);

        assertFalse(jwtService.isTokenValid("not-a-jwt"));
    }

    @Test
    void constructorRejectsShortSecret() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short", 3600000));
    }

    @Test
    void constructorRejectsBlankSecret() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("   ", 3600000));
    }

    @Test
    void constructorRejectsNonPositiveExpiration() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService(SECRET, 0));
    }

    private User sampleUser() {
        User user = new User();
        user.setId(42L);
        user.setFullName("Rahul Kumar");
        user.setEmail("rahul@example.com");
        user.setPhone("9876543210");
        user.setRole(Role.CITIZEN);
        user.setPasswordHash("$2a$10$hash");
        user.setActive(true);
        return user;
    }

    private String tokenWithExpiry(String secret, Date expiry) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        Date now = new Date();
        return Jwts.builder()
                .subject("42")
                .claim("email", "rahul@example.com")
                .claim("role", "CITIZEN")
                .issuedAt(now)
                .expiration(expiry)
                .signWith(key)
                .compact();
    }
}
