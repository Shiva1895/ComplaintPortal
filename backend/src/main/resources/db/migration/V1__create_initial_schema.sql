-- GramConnect Phase 2B - Initial schema (prototype)
-- Creates core tables for users, categories, complaints, assignments, status history, and feedback.

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT uq_users_phone UNIQUE (phone),
    CONSTRAINT ck_users_role CHECK (role IN ('CITIZEN', 'ADMIN', 'STAFF'))
);

CREATE TABLE complaint_categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_complaint_categories_name UNIQUE (name)
);

CREATE TABLE complaints (
    id BIGSERIAL PRIMARY KEY,
    complaint_code VARCHAR(30) NOT NULL,
    citizen_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    image_path VARCHAR(500),
    location_text VARCHAR(255),
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMPTZ,
    CONSTRAINT uq_complaints_complaint_code UNIQUE (complaint_code),
    CONSTRAINT fk_complaints_citizen FOREIGN KEY (citizen_id) REFERENCES users (id),
    CONSTRAINT fk_complaints_category FOREIGN KEY (category_id) REFERENCES complaint_categories (id),
    CONSTRAINT ck_complaints_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT ck_complaints_status CHECK (status IN ('SUBMITTED', 'ACKNOWLEDGED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED', 'REJECTED'))
);

CREATE TABLE complaint_assignments (
    id BIGSERIAL PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    staff_id BIGINT NOT NULL,
    assigned_by BIGINT NOT NULL,
    note VARCHAR(500),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_assignments_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id),
    CONSTRAINT fk_assignments_staff FOREIGN KEY (staff_id) REFERENCES users (id),
    CONSTRAINT fk_assignments_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id)
);

CREATE TABLE complaint_status_history (
    id BIGSERIAL PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    old_status VARCHAR(30),
    new_status VARCHAR(30) NOT NULL,
    note TEXT,
    changed_by BIGINT NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_status_history_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id),
    CONSTRAINT fk_status_history_changed_by FOREIGN KEY (changed_by) REFERENCES users (id),
    CONSTRAINT ck_status_history_old_status CHECK (old_status IS NULL OR old_status IN ('SUBMITTED', 'ACKNOWLEDGED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED', 'REJECTED')),
    CONSTRAINT ck_status_history_new_status CHECK (new_status IN ('SUBMITTED', 'ACKNOWLEDGED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'CLOSED', 'REJECTED'))
);

CREATE TABLE feedback (
    id BIGSERIAL PRIMARY KEY,
    complaint_id BIGINT NOT NULL,
    citizen_id BIGINT NOT NULL,
    rating INTEGER NOT NULL,
    comment TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_feedback_complaint_id UNIQUE (complaint_id),
    CONSTRAINT fk_feedback_complaint FOREIGN KEY (complaint_id) REFERENCES complaints (id),
    CONSTRAINT fk_feedback_citizen FOREIGN KEY (citizen_id) REFERENCES users (id),
    CONSTRAINT ck_feedback_rating CHECK (rating >= 1 AND rating <= 5)
);

-- Useful indexes for frequent lookups
CREATE INDEX idx_users_role ON users (role);

CREATE INDEX idx_complaints_citizen_id ON complaints (citizen_id);
CREATE INDEX idx_complaints_category_id ON complaints (category_id);
CREATE INDEX idx_complaints_status ON complaints (status);
CREATE INDEX idx_complaints_submitted_at ON complaints (submitted_at DESC);

CREATE INDEX idx_assignments_complaint_id ON complaint_assignments (complaint_id);
CREATE INDEX idx_assignments_staff_id ON complaint_assignments (staff_id);
CREATE INDEX idx_assignments_staff_active ON complaint_assignments (staff_id, is_active);
CREATE UNIQUE INDEX uq_assignments_one_active_per_complaint ON complaint_assignments (complaint_id) WHERE is_active = TRUE;

CREATE INDEX idx_status_history_complaint_id ON complaint_status_history (complaint_id);
CREATE INDEX idx_status_history_changed_at ON complaint_status_history (complaint_id, changed_at);

CREATE INDEX idx_feedback_citizen_id ON feedback (citizen_id);
