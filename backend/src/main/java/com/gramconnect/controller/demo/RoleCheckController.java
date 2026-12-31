package com.gramconnect.controller.demo;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Minimal protected endpoints used to verify JWT authentication and role access in Phase 3.
 * These endpoints are not complaint functionality.
 */
@RestController
@RequestMapping("/api")
public class RoleCheckController {

    @GetMapping("/citizen/me")
    public Map<String, String> citizenAccess() {
        return Map.of("access", "CITIZEN");
    }

    @GetMapping("/staff/me")
    public Map<String, String> staffAccess() {
        return Map.of("access", "STAFF");
    }

    @GetMapping("/admin/me")
    public Map<String, String> adminAccess() {
        return Map.of("access", "ADMIN");
    }
}
