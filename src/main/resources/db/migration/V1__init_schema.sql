-- V1__init_schema.sql
-- All timestamps stored as UTC in the database

CREATE TABLE IF NOT EXISTS users (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(255) NOT NULL,
    email      VARCHAR(255) NOT NULL UNIQUE,
    role       ENUM('TEACHER', 'PARENT') NOT NULL,
    timezone   VARCHAR(100) NOT NULL DEFAULT 'UTC',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS courses (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    teacher_id  BIGINT       NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_course_teacher FOREIGN KEY (teacher_id) REFERENCES users (id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS offerings (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    course_id   BIGINT       NOT NULL,
    teacher_id  BIGINT       NOT NULL,
    title       VARCHAR(255) NOT NULL,
    description TEXT,
    -- teacher's local timezone, used when displaying to the teacher
    teacher_timezone VARCHAR(100) NOT NULL DEFAULT 'UTC',
    max_students INT          NOT NULL DEFAULT 30,
    status      ENUM('DRAFT', 'PUBLISHED', 'CANCELLED') NOT NULL DEFAULT 'DRAFT',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_offering_course  FOREIGN KEY (course_id)  REFERENCES courses (id),
    CONSTRAINT fk_offering_teacher FOREIGN KEY (teacher_id) REFERENCES users (id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS sessions (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    offering_id BIGINT   NOT NULL,
    teacher_id  BIGINT   NOT NULL,
    -- stored as UTC
    start_time  DATETIME NOT NULL,
    end_time    DATETIME NOT NULL,
    created_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_session_offering FOREIGN KEY (offering_id) REFERENCES offerings (id),
    CONSTRAINT fk_session_teacher  FOREIGN KEY (teacher_id)  REFERENCES users (id),
    CONSTRAINT chk_session_times   CHECK (end_time > start_time)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS bookings (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id   BIGINT   NOT NULL,
    offering_id BIGINT   NOT NULL,
    status      ENUM('CONFIRMED', 'CANCELLED') NOT NULL DEFAULT 'CONFIRMED',
    booked_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_booking_parent   FOREIGN KEY (parent_id)   REFERENCES users (id),
    CONSTRAINT fk_booking_offering FOREIGN KEY (offering_id) REFERENCES offerings (id),
    -- a parent can only have one active booking per offering
    CONSTRAINT uq_booking UNIQUE (parent_id, offering_id)
) ENGINE = InnoDB;

-- Index to speed up conflict detection queries
CREATE INDEX idx_sessions_offering  ON sessions (offering_id);
CREATE INDEX idx_sessions_times     ON sessions (start_time, end_time);
CREATE INDEX idx_bookings_parent    ON bookings (parent_id, status);
CREATE INDEX idx_bookings_offering  ON bookings (offering_id, status);
