package com.gramconnect.dto.auth;

import java.time.OffsetDateTime;

public class RegisterResponse {

    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private String role;
    private boolean active;
    private OffsetDateTime createdAt;

    public RegisterResponse(Long id, String fullName, String email, String phone, String role, boolean active,
            OffsetDateTime createdAt) {
        this.id = id;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.role = role;
        this.active = active;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getRole() { return role; }
    public boolean isActive() { return active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
