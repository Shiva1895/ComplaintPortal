# GramConnect — Architecture & Planning Document

## Project
**GramConnect** — Digital Complaint Portal for Gram Panchayat

## Status
- **Phase:** 0 — Planning & repository foundation (documentation complete)
- **Code implementation:** Not started (awaiting explicit approval to begin Phase 1)
- **Date:** 2026-12-29

## Repository Inspection (current state)
**Repository:** `https://github.com/Shiva1895/ComplaintPortal.git` (cloned to `C:\Users\shiva\GramConnect\ComplaintPortal`)

**Observed structure:**
- `backend/` — empty
- `frontend/` — empty
- `documentation/` — created for this plan
- `.git/` — present; repository was empty at clone time
- No source files, build files, configs, or README existed

**Conclusion:** Greenfield implementation. No existing code/config to preserve. Frontend and backend will remain separate build units.

## Confirmed Default Decisions
1. **Frontend build tool:** Vite (React + Tailwind)
2. **Refresh-token strategy:** Short-lived JWT access token + long-lived refresh token (httpOnly cookie, server-side hashed storage/rotation)
3. **Complaint closure:** Admin closes a resolved complaint (citizen can view timeline/status; reopen not enabled in v1)
4. **Notifications v1:** In-app notifications only (email/SMS hooks designed but not enabled/faked without config)
5. **Reports export v1:** CSV

## Assumptions (v1)
- Single Gram Panchayat deployment (no multi-tenancy in v1).
- English UI first (structure can support i18n later).
- Image storage: local filesystem in dev (`uploads/` outside web root, served via authorized API) behind a `FileStorageService` abstraction for future S3-compatible storage.
- Complaint ID format: `GC-YYYYMMDD-XXXX` (date + sequence), unique and human-readable.
- Staff accounts are created by Admin (no public staff self-registration).

---

## 1. Complete System Architecture

### 1.1 High-level architecture
```text
[ Citizen Browser ]   [ Admin/Staff Browser ]
        |                     |
        +----------+----------+
                   | HTTPS
            [ React SPA (Vite + Tailwind) ]
                   |
                   | REST (JSON) + JWT Bearer
                   v
          [ Spring Boot API (/api/v1) ]
   ------------------------------------------------
   |  Security (JWT, RBAC, CORS)                  |
   |  Controllers (REST, validation)              |
   |  Services (business logic/workflow)          |
   |  Repositories (Spring Data JPA)              |
   |  Storage Service (image abstraction)         |
   |  Notification Service (in-app)               |
   |  Reporting/Analytics Service                 |
   ------------------------------------------------
          |                       |
          | JPA/JDBC              | File API
          v                       v
   [ PostgreSQL DB ]      [ Image Storage ]
                         (local dev / S3 in prod)

Production: Nginx/reverse proxy serves SPA static build and proxies /api to backend.
```

### 1.2 Key architectural decisions
- **Monorepo with strict separation:** `frontend/` and `backend/` are independent (npm/Maven). No shared runtime coupling.
- **Stateless REST + JWT:** access token for API auth; refresh token for renewal.
- **RBAC at API + service layer:** Spring Security role rules plus object-level ownership/assignment checks (prevents IDOR).
- **Workflow-enforced status transitions:** only valid transitions allowed; enforced in service layer.
- **Auditable history:** every status change/assignment recorded in `complaint_status_history`.
- **File storage abstraction:** `FileStorageService` interface; local implementation in v1.
- **PostgreSQL as source of truth:** relational integrity for users, complaints, assignments, history, notifications.
- **No fake integrations:** email/SMS not sent unless configured; v1 uses in-app notifications.
- **Migrations via Flyway:** versioned SQL migrations; no migration created without explaining impact.

### 1.3 Cross-cutting concerns
- **Validation:** Bean Validation (`@Valid`) on API inputs; frontend form validation for UX.
- **Error handling:** global `@ControllerAdvice` with consistent error payload.
- **Security:** BCrypt passwords, JWT expiry/rotation, CORS allowlist, upload validation, secured actuator.
- **Logging:** structured logs (request/user/complaint IDs), no passwords/tokens/PII secrets.
- **Transactions:** mutating operations (create complaint + images + history + notification) are transactional.
- **Configuration:** env-driven secrets/config; no secrets in source.

---

## 2. Frontend Architecture

### 2.1 Stack
- React.js (Vite)
- Tailwind CSS
- React Router
- Axios (or fetch wrapper) for REST API
- Form validation (lightweight; library choice confirmed during implementation)

### 2.2 Folder structure
```text
frontend/
  package.json
  vite.config.js
  tailwind.config.js
  postcss.config.js
  .env.example
  index.html
  public/
  src/
    main.jsx
    App.jsx
    index.css
    assets/
    config/
      env.js
      constants.js                # roles, statuses, routes
    api/
      httpClient.js               # base URL, auth header, refresh handling, errors
      auth.api.js
      users.api.js
      complaints.api.js
      admin.api.js
      staff.api.js
      notifications.api.js
      reports.api.js
      files.api.js
    auth/
      AuthContext.jsx
      AuthProvider.jsx
      useAuth.js
      tokenStorage.js
    routes/
      AppRoutes.jsx
      ProtectedRoute.jsx
      RoleRoute.jsx
    layouts/
      PublicLayout.jsx
      DashboardLayout.jsx
    components/
      common/                     # Button, Input, Select, Modal, Table, Badge, Spinner, Alert, Pagination
      forms/
      complaint/                  # ComplaintForm, ComplaintCard, StatusTimeline, ImagePicker
      charts/
    pages/
      public/
        HomePage.jsx
        LoginPage.jsx
        RegisterPage.jsx
      citizen/
        CitizenDashboard.jsx
        ProfilePage.jsx
        SubmitComplaintPage.jsx
        MyComplaintsPage.jsx
        ComplaintDetailsPage.jsx
        NotificationsPage.jsx
      admin/
        AdminDashboard.jsx
        ManageComplaintsPage.jsx
        ComplaintAssignPage.jsx
        ManageUsersPage.jsx
        ReportsPage.jsx
      staff/
        StaffDashboard.jsx
        AssignedComplaintsPage.jsx
        StaffComplaintDetailsPage.jsx
      shared/
        NotFoundPage.jsx
        UnauthorizedPage.jsx
    hooks/
      useComplaints.js
      usePagination.js
      useDebounce.js
    utils/
      validators.js
      formatters.js
      fileUtils.js
      roleUtils.js
```

### 2.3 Frontend patterns
- **Route guards:** `ProtectedRoute` (authenticated) + `RoleRoute` (role-specific).
- **Auth state:** context/provider holds user + access token state; refresh flow handled by API client.
- **Server data:** page/hooks manage loading/error/empty states; keep API calls in `api/` layer.
- **Role-based navigation:** menu items rendered by role; backend remains authority.
- **Uploads:** multipart form data; client-side type/size checks (jpg/png/webp, configurable max).
- **Error UX:** normalized API errors shown via alerts/toasts; no sensitive details exposed.

### 2.4 Route map
| Route | Access | Purpose |
|---|---|---|
| `/` | Public | Landing |
| `/login` | Public | Login |
| `/register` | Public | Citizen registration |
| `/citizen/dashboard` | CITIZEN | Citizen overview |
| `/citizen/profile` | CITIZEN | Profile |
| `/citizen/complaints/new` | CITIZEN | Submit complaint |
| `/citizen/complaints` | CITIZEN | My complaints |
| `/citizen/complaints/:id` | CITIZEN | Details/tracking |
| `/citizen/notifications` | CITIZEN | Notifications |
| `/admin/dashboard` | ADMIN | Admin metrics |
| `/admin/complaints` | ADMIN | Manage complaints |
| `/admin/complaints/:id` | ADMIN | Detail/assign/status |
| `/admin/users` | ADMIN | Manage users/staff |
| `/admin/reports` | ADMIN | Reports/export |
| `/staff/dashboard` | STAFF | Staff overview |
| `/staff/complaints` | STAFF | Assigned complaints |
| `/staff/complaints/:id` | STAFF | Update progress/status |
| `/unauthorized` | Authenticated/public | Access denied |
| `*` | Public | Not found |

---

## 3. Backend Package Architecture

### 3.1 Stack
- Java + Spring Boot
- Spring Web, Spring Security, Spring Data JPA, Validation
- PostgreSQL driver
- Flyway
- JWT library (jjwt or equivalent; chosen during implementation)
- Maven

### 3.2 Package structure
```text
backend/
  pom.xml
  .env.example
  src/main/java/com/gramconnect/
    GramConnectApplication.java
    config/
      SecurityConfig.java
      JwtConfig.java
      CorsConfig.java
      WebMvcConfig.java
      StorageProperties.java
    controller/
      AuthController.java
      UserController.java
      ComplaintController.java
      AdminComplaintController.java
      StaffComplaintController.java
      NotificationController.java
      ReportController.java
      FileController.java
    service/
      AuthService.java
      UserService.java
      ComplaintService.java
      AssignmentService.java
      ComplaintStatusService.java
      NotificationService.java
      ReportService.java
      FileStorageService.java
      impl/
        AuthServiceImpl.java
        UserServiceImpl.java
        ComplaintServiceImpl.java
        AssignmentServiceImpl.java
        ComplaintStatusServiceImpl.java
        NotificationServiceImpl.java
        ReportServiceImpl.java
        LocalFileStorageService.java
    repository/
      UserRepository.java
      RoleRepository.java
      CitizenProfileRepository.java
      ComplaintRepository.java
      ComplaintImageRepository.java
      ComplaintAssignmentRepository.java
      ComplaintStatusHistoryRepository.java
      NotificationRepository.java
      RefreshTokenRepository.java
    domain/
      entity/
        BaseEntity.java
        User.java
        Role.java
        CitizenProfile.java
        Complaint.java
        ComplaintImage.java
        ComplaintAssignment.java
        ComplaintStatusHistory.java
        Notification.java
        RefreshToken.java
      enums/
        RoleName.java
        ComplaintStatus.java
        ComplaintCategory.java
        Priority.java
        NotificationType.java
    dto/
      request/
        RegisterRequest.java
        LoginRequest.java
        RefreshTokenRequest.java
        UpdateProfileRequest.java
        ChangePasswordRequest.java
        CreateComplaintRequest.java
        AssignComplaintRequest.java
        UpdateComplaintStatusRequest.java
        ComplaintFilterRequest.java
      response/
        ApiResponse.java
        ApiErrorResponse.java
        AuthResponse.java
        UserResponse.java
        ComplaintResponse.java
        ComplaintDetailResponse.java
        ComplaintHistoryResponse.java
        NotificationResponse.java
        DashboardStatsResponse.java
        ReportSummaryResponse.java
        PagedResponse.java
    mapper/
      UserMapper.java
      ComplaintMapper.java
      NotificationMapper.java
    security/
      JwtTokenProvider.java
      JwtAuthenticationFilter.java
      CustomUserDetailsService.java
      UserPrincipal.java
      RestAuthenticationEntryPoint.java
      RestAccessDeniedHandler.java
    exception/
      GlobalExceptionHandler.java
      ResourceNotFoundException.java
      BadRequestException.java
      ConflictException.java
      ForbiddenOperationException.java
      FileStorageException.java
    util/
      ComplaintIdGenerator.java
      DateTimeUtil.java
      SecurityUtil.java
  src/main/resources/
    application.yml
    application-dev.yml
    application-prod.yml
    db/migration/                 # Flyway SQL (created only with approval + impact note)
  src/test/java/com/gramconnect/
    ... unit and integration tests
```

### 3.3 Layering rules
- **Controller:** HTTP mapping, validation, auth boundary; no business rules.
- **Service:** business rules, workflow transitions, transactions, authorization checks.
- **Repository:** persistence/query only.
- **DTOs:** API contracts; never expose entities or `password_hash`.
- **Mapper:** explicit entity<->DTO mapping.
- **Exception handling:** domain exceptions mapped to consistent HTTP errors.

---

## 4. Database ER Diagram

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned
    USERS ||--o| CITIZEN_PROFILES : owns
    USERS ||--o{ COMPLAINTS : submits
    USERS ||--o{ COMPLAINT_ASSIGNMENTS : "assigned as staff"
    USERS ||--o{ COMPLAINT_ASSIGNMENTS : "assigned by admin"
    USERS ||--o{ COMPLAINT_STATUS_HISTORY : changes
    USERS ||--o{ NOTIFICATIONS : receives
    USERS ||--o{ REFRESH_TOKENS : has

    COMPLAINTS ||--o{ COMPLAINT_IMAGES : contains
    COMPLAINTS ||--o{ COMPLAINT_ASSIGNMENTS : has
    COMPLAINTS ||--o{ COMPLAINT_STATUS_HISTORY : tracks
    COMPLAINTS ||--o{ NOTIFICATIONS : references

    USERS {
        bigint id PK
        varchar full_name
        varchar email UK
        varchar phone UK
        varchar password_hash
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }
    ROLES {
        bigint id PK
        varchar name UK
    }
    USER_ROLES {
        bigint user_id PK_FK
        bigint role_id PK_FK
    }
    CITIZEN_PROFILES {
        bigint id PK
        bigint user_id FK_UK
        varchar address_line
        varchar village
        varchar ward
        varchar pincode
    }
    COMPLAINTS {
        bigint id PK
        varchar complaint_code UK
        bigint citizen_id FK
        varchar title
        text description
        varchar category
        varchar priority
        varchar status
        varchar location_text
        decimal latitude
        decimal longitude
        timestamptz submitted_at
        timestamptz resolved_at
        timestamptz closed_at
        timestamptz updated_at
    }
    COMPLAINT_IMAGES {
        bigint id PK
        bigint complaint_id FK
        varchar file_name
        varchar content_type
        bigint file_size
        varchar storage_path
        timestamptz uploaded_at
    }
    COMPLAINT_ASSIGNMENTS {
        bigint id PK
        bigint complaint_id FK
        bigint staff_id FK
        bigint assigned_by FK
        varchar note
        timestamptz assigned_at
        boolean is_active
    }
    COMPLAINT_STATUS_HISTORY {
        bigint id PK
        bigint complaint_id FK
        varchar from_status
        varchar to_status
        varchar note
        bigint changed_by FK
        timestamptz changed_at
    }
    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
        bigint complaint_id FK
        varchar type
        varchar title
        text message
        boolean is_read
        timestamptz created_at
        timestamptz read_at
    }
    REFRESH_TOKENS {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK
        timestamptz expires_at
        timestamptz revoked_at
        timestamptz created_at
    }
```

---

## 5. Database Table Design

### 5.1 `users`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| full_name | VARCHAR(100) | NOT NULL | |
| email | VARCHAR(150) | NOT NULL, UNIQUE | login/contact |
| phone | VARCHAR(20) | NOT NULL, UNIQUE | contact/login support |
| password_hash | VARCHAR(255) | NOT NULL | BCrypt only |
| is_active | BOOLEAN | NOT NULL DEFAULT TRUE | disable account |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |
| updated_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |

### 5.2 `roles`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| name | VARCHAR(30) | NOT NULL, UNIQUE | `CITIZEN`,`ADMIN`,`STAFF` |

### 5.3 `user_roles`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| user_id | BIGINT | PK, FK -> users(id) ON DELETE CASCADE | |
| role_id | BIGINT | PK, FK -> roles(id) ON DELETE RESTRICT | |

Index: `idx_user_roles_role_id (role_id)`.

### 5.4 `citizen_profiles`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| user_id | BIGINT | NOT NULL, UNIQUE, FK -> users(id) ON DELETE CASCADE | |
| address_line | VARCHAR(255) | NULL | |
| village | VARCHAR(100) | NULL | |
| ward | VARCHAR(50) | NULL | |
| pincode | VARCHAR(10) | NULL | |

### 5.5 `complaints`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| complaint_code | VARCHAR(30) | NOT NULL, UNIQUE | e.g. `GC-20261229-0001` |
| citizen_id | BIGINT | NOT NULL, FK -> users(id) | owner |
| title | VARCHAR(150) | NOT NULL | |
| description | TEXT | NOT NULL | |
| category | VARCHAR(50) | NOT NULL | controlled enum/string |
| priority | VARCHAR(20) | NOT NULL DEFAULT 'MEDIUM' | LOW/MEDIUM/HIGH |
| status | VARCHAR(30) | NOT NULL DEFAULT 'SUBMITTED' | workflow state |
| location_text | VARCHAR(255) | NULL | |
| latitude | DECIMAL(10,7) | NULL | optional |
| longitude | DECIMAL(10,7) | NULL | optional |
| submitted_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |
| resolved_at | TIMESTAMPTZ | NULL | set on resolve |
| closed_at | TIMESTAMPTZ | NULL | set on close |
| updated_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |

Indexes: `idx_complaints_citizen_id`, `idx_complaints_status`, `idx_complaints_category`, `idx_complaints_submitted_at`.

### 5.6 `complaint_images`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| complaint_id | BIGINT | NOT NULL, FK -> complaints(id) ON DELETE CASCADE | |
| file_name | VARCHAR(255) | NOT NULL | original name (sanitized) |
| content_type | VARCHAR(100) | NOT NULL | validated MIME |
| file_size | BIGINT | NOT NULL | bytes |
| storage_path | VARCHAR(500) | NOT NULL | server-generated path/key |
| uploaded_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |

Index: `idx_complaint_images_complaint_id`.

### 5.7 `complaint_assignments`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| complaint_id | BIGINT | NOT NULL, FK -> complaints(id) ON DELETE CASCADE | |
| staff_id | BIGINT | NOT NULL, FK -> users(id) | assignee |
| assigned_by | BIGINT | NOT NULL, FK -> users(id) | admin |
| note | VARCHAR(500) | NULL | |
| assigned_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |
| is_active | BOOLEAN | NOT NULL DEFAULT TRUE | current assignment |

Indexes: `idx_assignments_staff_active (staff_id,is_active)`, `idx_assignments_complaint_active (complaint_id,is_active)`.
Rule: one active assignment per complaint (service-enforced; optional partial unique index considered in migration).

### 5.8 `complaint_status_history`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| complaint_id | BIGINT | NOT NULL, FK -> complaints(id) ON DELETE CASCADE | |
| from_status | VARCHAR(30) | NULL | null on initial submit |
| to_status | VARCHAR(30) | NOT NULL | |
| note | VARCHAR(500) | NULL | reason/resolution note |
| changed_by | BIGINT | NOT NULL, FK -> users(id) | actor |
| changed_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |

Index: `idx_status_history_complaint_changed_at (complaint_id, changed_at)`.

### 5.9 `notifications`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| user_id | BIGINT | NOT NULL, FK -> users(id) ON DELETE CASCADE | recipient |
| complaint_id | BIGINT | NULL, FK -> complaints(id) ON DELETE SET NULL | related complaint |
| type | VARCHAR(50) | NOT NULL | e.g. STATUS_CHANGED |
| title | VARCHAR(150) | NOT NULL | |
| message | TEXT | NOT NULL | |
| is_read | BOOLEAN | NOT NULL DEFAULT FALSE | |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |
| read_at | TIMESTAMPTZ | NULL | |

Index: `idx_notifications_user_read_created (user_id, is_read, created_at DESC)`.

### 5.10 `refresh_tokens`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGSERIAL | PK | |
| user_id | BIGINT | NOT NULL, FK -> users(id) ON DELETE CASCADE | |
| token_hash | VARCHAR(255) | NOT NULL, UNIQUE | hash only, never raw token |
| expires_at | TIMESTAMPTZ | NOT NULL | |
| revoked_at | TIMESTAMPTZ | NULL | rotation/logout |
| created_at | TIMESTAMPTZ | NOT NULL DEFAULT now() | |

Index: `idx_refresh_tokens_user_id`.

### Migration impact note (for Phase 2)
- Initial migration will be **additive only** (create tables/indexes/foreign keys/role seed rows).
- No destructive operations (no drop/truncate/alter of existing data) because DB starts empty.
- Any future migration will include: purpose, impact, rollback/mitigation note, and data-safety check before applying.

---

## 6. API Endpoint Documentation

**Base URL:** `/api/v1`  
**Auth:** `Authorization: Bearer <access_token>` (except public auth endpoints)  
**Content type:** JSON; multipart for complaint creation/image upload.

**Standard success envelope:**
```json
{ "success": true, "data": {}, "message": "...", "timestamp": "2026-12-29T12:00:00Z" }
```

**Standard error envelope:**
```json
{ "success": false, "error": { "code": "VALIDATION_ERROR", "message": "...", "details": [] }, "timestamp": "2026-12-29T12:00:00Z" }
```

### 6.1 Authentication
| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/auth/register` | Public | Register citizen (role CITIZEN) |
| POST | `/auth/login` | Public | Login; returns access token + sets refresh cookie |
| POST | `/auth/refresh` | Public (valid refresh cookie/token) | Rotate refresh token and issue new access token |
| POST | `/auth/logout` | Authenticated | Revoke refresh token / clear cookie |
| GET | `/auth/me` | Authenticated | Current user identity and role |

### 6.2 Users / Profile
| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/users/me` | Authenticated | Get own profile |
| PUT | `/users/me` | Authenticated | Update own profile |
| PATCH | `/users/me/password` | Authenticated | Change password (current password required) |
| GET | `/admin/users` | ADMIN | List users (role/status/q/page/size) |
| POST | `/admin/staff` | ADMIN | Create staff account |
| PATCH | `/admin/users/{id}/status` | ADMIN | Activate/deactivate user |

### 6.3 Citizen complaints
| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/complaints` | CITIZEN | Create complaint (multipart: `data` + `images[]`) |
| GET | `/complaints/my` | CITIZEN | List own complaints (status/page/size/sort) |
| GET | `/complaints/{id}` | CITIZEN owner / ADMIN / assigned STAFF | Complaint detail + images |
| GET | `/complaints/{id}/track` | CITIZEN owner / ADMIN / assigned STAFF | Status timeline |
| POST | `/complaints/{id}/images` | CITIZEN owner (rule-limited) | Add images (only while SUBMITTED/ACKNOWLEDGED) |

### 6.4 Admin complaints / dashboard
| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/admin/complaints` | ADMIN | List/filter all complaints |
| GET | `/admin/complaints/{id}` | ADMIN | Full complaint detail |
| POST | `/admin/complaints/{id}/assign` | ADMIN | Assign/reassign staff |
| PATCH | `/admin/complaints/{id}/status` | ADMIN | Admin status update (allowed transitions) |
| GET | `/admin/dashboard/stats` | ADMIN | Dashboard metrics |

### 6.5 Staff complaints
| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/staff/complaints` | STAFF | List assigned complaints |
| GET | `/staff/complaints/{id}` | STAFF (assigned) | Assigned complaint detail |
| PATCH | `/staff/complaints/{id}/status` | STAFF (assigned) | Update status (allowed transitions) |
| POST | `/staff/complaints/{id}/notes` | STAFF (assigned) | Add progress note (history entry) |

### 6.6 Notifications
| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/notifications` | Authenticated | My notifications (paged) |
| PATCH | `/notifications/{id}/read` | Authenticated owner | Mark notification read |
| PATCH | `/notifications/read-all` | Authenticated | Mark all read |

### 6.7 Reports
| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/admin/reports/summary` | ADMIN | Summary metrics by date range |
| GET | `/admin/reports/complaints-by-status` | ADMIN | Status aggregation |
| GET | `/admin/reports/complaints-by-category` | ADMIN | Category aggregation |
| GET | `/admin/reports/export` | ADMIN | CSV export (filtered) |

### 6.8 Files
| Method | Endpoint | Access | Description |
|---|---|---|---|
| GET | `/files/complaints/{complaintId}/images/{imageId}` | Owner / assigned STAFF / ADMIN | Authorized image fetch (no public raw file path) |

### 6.9 Common error codes
| HTTP | Code | When |
|---|---|---|
| 400 | VALIDATION_ERROR / BAD_REQUEST | Invalid input/state |
| 401 | UNAUTHORIZED | Missing/invalid/expired token |
| 403 | FORBIDDEN | Role/ownership violation |
| 404 | NOT_FOUND | Resource not found |
| 409 | CONFLICT | Duplicate email/phone or conflicting state |
| 413 | PAYLOAD_TOO_LARGE | File too large |
| 415 | UNSUPPORTED_MEDIA_TYPE | Invalid file type |
| 500 | INTERNAL_ERROR | Unexpected server error (no sensitive details) |

---

## 7. Authentication and Authorization Design

### 7.1 Authentication flow
1. **Register (citizen):** validate input -> hash password with BCrypt -> create user + CITIZEN role + citizen profile.
2. **Login:** verify credentials + active status -> issue access JWT + refresh token.
3. **Access token:** short-lived (e.g. 15 min), sent as `Authorization: Bearer ...`.
4. **Refresh token:** long-lived (e.g. 7-14 days), stored as httpOnly cookie; server stores only hash in `refresh_tokens` for rotation/revocation.
5. **Refresh:** validate cookie token hash + expiry + not revoked -> rotate (revoke old, issue new) -> return new access token.
6. **Logout:** revoke active refresh token and clear cookie.

### 7.2 JWT claims (minimal)
- `sub`: user id
- `roles`: [CITIZEN|ADMIN|STAFF]
- `iat`, `exp`
- `jti` (optional, for traceability)

No passwords, secrets, or unnecessary PII in tokens.

### 7.3 Authorization rules (RBAC + object-level)
- **Public:** register, login, refresh.
- **CITIZEN:** create/view/track own complaints; manage own profile/notifications.
- **STAFF:** view/update only assigned complaints; manage own profile/notifications.
- **ADMIN:** manage complaints, assignments, users/staff, reports, dashboard.

**Object-level checks (mandatory):**
- Citizen complaint access: `complaint.citizen_id == currentUser.id`.
- Staff complaint access: active assignment exists for `staff_id == currentUser.id`.
- Files/notifications follow same ownership/assignment/admin rule.

### 7.4 Security controls
- BCrypt password hashing.
- Bean Validation + input sanitization rules.
- CORS allowlist for frontend origin.
- Stateless API CSRF disabled; refresh-cookie endpoint protected by httpOnly/same-site/secure cookie settings.
- Upload checks: allowed MIME/extension, max size, generated filenames, no path traversal.
- Rate-limiting/throttling for auth endpoints (basic).
- Actuator restricted.
- Secrets via environment variables / external config.

---

## 8. Complaint Lifecycle and Workflow

### 8.1 Statuses
- `SUBMITTED`
- `ACKNOWLEDGED`
- `ASSIGNED`
- `IN_PROGRESS`
- `RESOLVED`
- `CLOSED`
- `REJECTED`

### 8.2 Allowed transitions (service-enforced)
| From | To | Actor | Rule |
|---|---|---|---|
| (new) | SUBMITTED | CITIZEN/system | On complaint creation |
| SUBMITTED | ACKNOWLEDGED | ADMIN | Review accepted |
| SUBMITTED | REJECTED | ADMIN | Reason required |
| ACKNOWLEDGED | ASSIGNED | ADMIN | Active staff assignment required/created |
| ACKNOWLEDGED | REJECTED | ADMIN | Reason required |
| ASSIGNED | IN_PROGRESS | STAFF (assigned) | Work started |
| IN_PROGRESS | RESOLVED | STAFF (assigned) | Resolution note required |
| RESOLVED | CLOSED | ADMIN | Final closure |

Invalid transitions return `400 BAD_REQUEST` (or domain conflict) with clear message.

### 8.3 Workflow side effects (transactional)
- **Create complaint:** save complaint + images metadata + initial status history (`null -> SUBMITTED`) + notify admins.
- **Assign:** create assignment (deactivate previous active) + status history + status to `ASSIGNED` (if valid) + notify staff + notify citizen.
- **Status update:** validate transition + update complaint status/timestamps + append history + notify relevant users.
- **Reject/resolve:** require note.
- **Close:** admin only; sets `closed_at`.

### 8.4 Notification events (v1 in-app)
| Event | Recipient(s) |
|---|---|
| Complaint submitted | Admin(s) |
| Complaint acknowledged/rejected | Citizen |
| Complaint assigned | Staff, Citizen |
| Status changed to in-progress/resolved/closed | Citizen (and optionally admin) |

### 8.5 Tracking
Citizen sees complaint timeline from `complaint_status_history` ordered by `changed_at`, including status, note (safe), timestamp, and actor role (not sensitive details).

---

## 9. Development Phases

### Phase 0 — Planning & repository foundation (current)
- Inspect repository (done).
- Produce architecture/plan (this document).
- **Files:** `documentation/ARCHITECTURE_AND_PLAN.md` (done), `README.md` (optional, approval-based).
- **Tests:** N/A.
- **Exit criteria:** user approves plan and authorizes Phase 1.

### Phase 1 — Backend foundation
- **Will develop:** Spring Boot Maven project, package structure, base config, health endpoint, CORS, global exception handling, common response/error DTOs.
- **Files to create/modify:** `backend/pom.xml`, `backend/src/main/java/com/gramconnect/**` (application/config/exception/dto base), `backend/src/main/resources/application*.yml`, `backend/.gitignore` (if needed).
- **Tests:** context load test, health endpoint test.
- **No DB-destructive actions.**

### Phase 2 — Database & migrations
- **Will develop:** Flyway config, initial schema migration, role seed.
- **Files:** `backend/src/main/resources/db/migration/V1__init_schema.sql` (and seed file if separated).
- **Impact (before creation):** additive schema creation only on empty DB; creates tables/indexes/FKs; inserts 3 role rows. No drops/truncates. Rollback by dropping DB in dev only if needed.
- **Tests:** migration/application startup against test PostgreSQL (Testcontainers preferred).

### Phase 3 — Authentication & RBAC
- **Will develop:** register/login/refresh/logout/me, JWT security filter, user/profile endpoints, admin staff creation.
- **Files:** security, auth/user controllers/services/repos/DTOs/mappers.
- **Tests:** auth service unit tests; MockMvc integration tests for auth and role access.

### Phase 4 — Complaint core (citizen)
- **Will develop:** complaint submission, image upload, ID generation, my complaints, detail, tracking.
- **Files:** complaint/image/storage modules.
- **Tests:** create/validation/ownership/upload tests.

### Phase 5 — Admin & staff workflows
- **Will develop:** admin list/filter/assign/status, staff assigned list/status/notes, dashboards.
- **Files:** admin/staff controllers/services/query logic.
- **Tests:** workflow transition tests, assignment tests, IDOR tests.

### Phase 6 — Notifications & reports
- **Will develop:** in-app notification records/APIs, report aggregations, CSV export.
- **Files:** notification/report modules.
- **Tests:** notification emission tests, aggregation/export tests.

### Phase 7 — Frontend foundation
- **Will develop:** Vite React app, Tailwind, routing, layouts, API client, auth context/guards.
- **Files:** `frontend/**` skeleton/config.
- **Tests:** lint/build.

### Phase 8 — Frontend role features
- **Will develop:** citizen/admin/staff pages, forms, dashboards, timeline, notifications.
- **Files:** frontend pages/components/hooks/api.
- **Tests:** build + smoke flow checklist (+ selected component tests).

### Phase 9 — Hardening & deployment prep
- **Will develop:** security hardening, docs, env examples, Docker/run instructions (if approved).
- **Files:** docs/config/docker files as approved.
- **Tests:** full backend tests, frontend build, end-to-end smoke checklist.

---

## 10. Testing Strategy

### 10.1 Backend
- **Unit tests (JUnit 5, Mockito):** workflow transitions, assignment rules, complaint ID generation, ownership/authorization checks, validators, mappers.
- **Repository tests:** custom filters/pagination queries.
- **Integration tests (Spring Boot Test + MockMvc):** real API behavior, validation, RBAC, IDOR, upload constraints, transaction boundaries.
- **Database tests:** Testcontainers PostgreSQL preferred for migration/query fidelity.
- **Security tests:** unauthenticated/ wrong role/ wrong owner/ unassigned staff access denied.

### 10.2 Frontend
- **Static/build:** `npm run lint` (when configured), `npm run build`.
- **Component tests (Vitest + React Testing Library, when added):** route guards, critical forms, status timeline/badges.
- **Manual smoke tests per phase:**
  - Citizen: register -> login -> submit complaint with image -> track.
  - Admin: view -> acknowledge -> assign -> close -> export report.
  - Staff: view assigned -> in progress -> resolve.
  - Unauthorized access blocked.

### 10.3 Test data / safety
- No destructive DB commands.
- Tests use isolated test DB/schema.
- No real secrets in tests; use test config.

### 10.4 Quality gates before phase completion
- Relevant tests pass.
- No secrets/passwords in logs or responses.
- Validation and error handling present.
- Changed files reviewed for consistency.

---

## 11. Deployment Architecture

### 11.1 Production topology
```text
Internet
  -> HTTPS (TLS cert)
  -> Nginx / Reverse Proxy
       -> /            : React static build
       -> /api/*       : Spring Boot backend (internal:8080)
Spring Boot
  -> PostgreSQL (private network / managed service)
  -> Upload storage (persistent volume or S3-compatible bucket)
```

### 11.2 Environment configuration
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- `JWT_SECRET`, `JWT_ACCESS_TTL_MINUTES`, `JWT_REFRESH_TTL_DAYS`
- `CORS_ALLOWED_ORIGINS`
- `UPLOAD_DIR`, `MAX_FILE_SIZE_MB`
- `SPRING_PROFILES_ACTIVE`

### 11.3 Deployment practices
- Build frontend (`npm run build`) and serve static assets via Nginx.
- Run backend as systemd service or container.
- Flyway migrations run in controlled startup; migration reviewed before production apply.
- DB backups scheduled; uploads backed up.
- Health endpoint `/actuator/health` exposed only internally or protected.
- Logs collected without sensitive data.

### 11.4 Dev run (planned)
- PostgreSQL local instance.
- Backend: `mvn spring-boot:run` (dev profile).
- Frontend: `npm run dev` (Vite) with API proxy to backend.

---

## Implementation Notes / Guardrails
- No fake features or fake integrations.
- No passwords/sensitive fields in API responses or logs.
- No destructive DB commands.
- No migration without impact explanation.
- Do not overwrite existing files without inspecting first.
- Keep frontend/backend separated.
- Work phase by phase and wait for approval before implementing code.

## Next Step (requires your approval)
**Phase 1 — Backend foundation** (Spring Boot skeleton only, no business features, no DB migrations).

If you approve, I will start Phase 1 by:
1. Explaining exactly what will be developed.
2. Listing files to be created/modified.
3. Explaining implementation details.
4. Implementing only Phase 1.
5. Running relevant tests.
6. Reporting results and remaining issues.
