package com.gramconnect.dto.auth;

public class LoginResponse {

    private String token;
    private String tokenType;
    private long expiresInMs;
    private UserSummary user;

    public LoginResponse(String token, String tokenType, long expiresInMs, UserSummary user) {
        this.token = token;
        this.tokenType = tokenType;
        this.expiresInMs = expiresInMs;
        this.user = user;
    }

    public String getToken() { return token; }
    public String getTokenType() { return tokenType; }
    public long getExpiresInMs() { return expiresInMs; }
    public UserSummary getUser() { return user; }

    public static class UserSummary {
        private Long id;
        private String fullName;
        private String email;
        private String role;

        public UserSummary(Long id, String fullName, String email, String role) {
            this.id = id;
            this.fullName = fullName;
            this.email = email;
            this.role = role;
        }

        public Long getId() { return id; }
        public String getFullName() { return fullName; }
        public String getEmail() { return email; }
        public String getRole() { return role; }
    }
}
