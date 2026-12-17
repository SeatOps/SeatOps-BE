-- ERD v3 전환: 레거시(ver01) 테이블을 지우고 docs/erd-v3-ddl.md 6절의 19개 테이블을 만든다.
-- 레거시 데이터는 이전하지 않는다.

-- 1. 레거시 테이블 삭제 (FK 자식 → 부모 순서)
DROP TABLE IF EXISTS `reservation`;
DROP TABLE IF EXISTS `blocked_seat`;
DROP TABLE IF EXISTS `lecture`;
DROP TABLE IF EXISTS `seat`;
DROP TABLE IF EXISTS `jwt_refresh_entity`;
DROP TABLE IF EXISTS `subject`;
DROP TABLE IF EXISTS `instructor`;
DROP TABLE IF EXISTS `classroom`;
DROP TABLE IF EXISTS `user`;

-- 2. ERD v3
-- MySQL 8.0.16 이상
-- DATETIME의 저장 시간대는 애플리케이션에서 하나로 통일한다.

CREATE TABLE academy (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    logo_key VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_academy_name (name),

    CONSTRAINT ck_academy_status
        CHECK (status IN ('ACTIVE', 'SUSPENDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NULL,
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    suspended_reason VARCHAR(20) NULL,

    login_id VARCHAR(30) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL,
    email_verified_at DATETIME(6) NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_users_login_id (login_id),
    UNIQUE KEY uk_users_academy_email (academy_id, email),
    UNIQUE KEY uk_users_academy_id (academy_id, id),
    KEY idx_users_academy_status (academy_id, status),

    CONSTRAINT fk_users_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id),

    CONSTRAINT ck_users_role
        CHECK (role IN ('SUPER_ADMIN', 'ACADEMY_ADMIN', 'STUDENT')),

    CONSTRAINT ck_users_status
        CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED')),

    CONSTRAINT ck_users_academy_role
        CHECK (
            (role = 'SUPER_ADMIN' AND academy_id IS NULL)
            OR (role <> 'SUPER_ADMIN' AND academy_id IS NOT NULL)
        )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


-- 초대 대기 중인 관리자. 수락 시 users 행을 만들고 used_at을 채운다.
CREATE TABLE admin_invitation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,

    name VARCHAR(50) NOT NULL,
    login_id VARCHAR(30) NOT NULL,
    email VARCHAR(100) NOT NULL,

    token_hash BINARY(32) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_invitation_token (token_hash),
    KEY idx_admin_invitation_academy (academy_id),
    KEY idx_admin_invitation_login_id (login_id, expires_at),

    CONSTRAINT fk_admin_invitation_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE student (
    user_id BIGINT NOT NULL,
    academy_id BIGINT NOT NULL,

    attendance_number CHAR(4) NOT NULL,
    student_phone VARCHAR(20) NOT NULL,
    parent_phone VARCHAR(20) NOT NULL,

    PRIMARY KEY (user_id),
    UNIQUE KEY uk_student_academy_user (academy_id, user_id),
    UNIQUE KEY uk_student_academy_attendance (academy_id, attendance_number),

    CONSTRAINT fk_student_user_tenant
        FOREIGN KEY (academy_id, user_id) REFERENCES users (academy_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE user_consent (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,

    consent_type VARCHAR(20) NOT NULL,
    policy_version VARCHAR(30) NOT NULL,
    agreed BOOLEAN NOT NULL,
    recorded_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    KEY idx_user_consent_user_type (user_id, consent_type, recorded_at),

    CONSTRAINT fk_user_consent_user
        FOREIGN KEY (user_id) REFERENCES users (id),

    CONSTRAINT ck_user_consent_type
        CHECK (consent_type IN ('TERMS', 'PRIVACY', 'MARKETING'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE subject (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    name VARCHAR(30) NOT NULL,
    name_active VARCHAR(30)
        GENERATED ALWAYS AS (IF(deleted_at IS NULL, name, NULL)) STORED,

    deleted_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_subject_academy_id (academy_id, id),
    UNIQUE KEY uk_subject_name_active (academy_id, name_active),

    CONSTRAINT fk_subject_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE instructor (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    name VARCHAR(30) NOT NULL,
    name_active VARCHAR(30)
        GENERATED ALWAYS AS (IF(deleted_at IS NULL, name, NULL)) STORED,

    deleted_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_instructor_academy_id (academy_id, id),
    UNIQUE KEY uk_instructor_name_active (academy_id, name_active),

    CONSTRAINT fk_instructor_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE course (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    instructor_id BIGINT NOT NULL,

    grade VARCHAR(20) NOT NULL,
    name VARCHAR(100) NOT NULL,
    name_active VARCHAR(100)
        GENERATED ALWAYS AS (IF(deleted_at IS NULL, name, NULL)) STORED,

    -- 가입 코드. 화면 표기 XXXX-XXXX, 0/O/1/I/L 제외. 비활성화·삭제 시 NULL
    join_code CHAR(8) NULL,

    deleted_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_course_academy_id (academy_id, id),
    UNIQUE KEY uk_course_join_code (join_code),
    UNIQUE KEY uk_course_name_active (academy_id, name_active),
    KEY idx_course_academy_subject (academy_id, subject_id),

    CONSTRAINT fk_course_subject_tenant
        FOREIGN KEY (academy_id, subject_id) REFERENCES subject (academy_id, id),

    CONSTRAINT fk_course_instructor_tenant
        FOREIGN KEY (academy_id, instructor_id) REFERENCES instructor (academy_id, id),

    CONSTRAINT ck_course_grade
        CHECK (grade IN ('MIDDLE', 'HIGH1', 'HIGH2', 'HIGH3', 'COMMON'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE enrollment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_enrollment_user_course (user_id, course_id),
    KEY idx_enrollment_academy_course (academy_id, course_id),

    CONSTRAINT fk_enrollment_student_tenant
        FOREIGN KEY (academy_id, user_id) REFERENCES student (academy_id, user_id),

    CONSTRAINT fk_enrollment_course_tenant
        FOREIGN KEY (academy_id, course_id) REFERENCES course (academy_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE classroom (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    name VARCHAR(50) NOT NULL,
    name_active VARCHAR(50)
        GENERATED ALWAYS AS (IF(deleted_at IS NULL, name, NULL)) STORED,

    -- 회차 등록 때 기본으로 고르는 템플릿
    active_template_id BIGINT NULL,
    lock_version BIGINT NOT NULL DEFAULT 0,

    deleted_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_classroom_academy_id (academy_id, id),
    UNIQUE KEY uk_classroom_name_active (academy_id, name_active),
    KEY idx_classroom_active_template (academy_id, id, active_template_id),

    CONSTRAINT fk_classroom_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


-- 교실 하나에 템플릿 여러 개(기본, 시험 대형 등)
CREATE TABLE seat_template (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    classroom_id BIGINT NOT NULL,

    name VARCHAR(100) NOT NULL,
    name_active VARCHAR(100)
        GENERATED ALWAYS AS (IF(deleted_at IS NULL, name, NULL)) STORED,
    lock_version BIGINT NOT NULL DEFAULT 0,

    deleted_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_template_academy_id (academy_id, id),
    UNIQUE KEY uk_template_academy_classroom_id (academy_id, classroom_id, id),
    UNIQUE KEY uk_template_name_active (classroom_id, name_active),

    CONSTRAINT fk_template_classroom_tenant
        FOREIGN KEY (academy_id, classroom_id) REFERENCES classroom (academy_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


-- 교실이 기본으로 쓰는 템플릿은 그 교실의 템플릿이어야 한다.
ALTER TABLE classroom
    ADD CONSTRAINT fk_classroom_active_template
    FOREIGN KEY (academy_id, id, active_template_id)
    REFERENCES seat_template (academy_id, classroom_id, id);


-- 템플릿의 불변 버전. 칸 종류(SEAT/AISLE/TV/PILLAR/DOOR/WALL/EMPTY/CUSTOM)는 layout_json에 둔다.
CREATE TABLE template_version (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    template_id BIGINT NOT NULL,

    version_no INT NOT NULL,
    layout_json JSON NOT NULL,
    content_hash CHAR(64) NOT NULL,
    row_count SMALLINT UNSIGNED NOT NULL,
    col_count SMALLINT UNSIGNED NOT NULL,
    seat_count SMALLINT UNSIGNED NOT NULL,

    -- 불변이라 updated_at 없음
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_version_academy_id (academy_id, id),
    UNIQUE KEY uk_version_template_no (template_id, version_no),

    CONSTRAINT fk_version_template_tenant
        FOREIGN KEY (academy_id, template_id) REFERENCES seat_template (academy_id, id),

    CONSTRAINT ck_version_grid
        CHECK (row_count > 0 AND col_count > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


-- 예약 가능한 좌석 칸만 행으로 둔다(통로·TV 등은 layout_json에만 있음).
CREATE TABLE seat (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    version_id BIGINT NOT NULL,

    seat_number VARCHAR(20) NOT NULL,
    row_idx SMALLINT UNSIGNED NOT NULL,
    col_idx SMALLINT UNSIGNED NOT NULL,

    PRIMARY KEY (id),
    -- 예약·차단 좌석이 그 버전의 좌석인지 확인하는 FK 대상
    UNIQUE KEY uk_seat_academy_version_id (academy_id, version_id, id),
    UNIQUE KEY uk_seat_number (version_id, seat_number),
    UNIQUE KEY uk_seat_position (version_id, row_idx, col_idx),

    CONSTRAINT fk_seat_version_tenant
        FOREIGN KEY (academy_id, version_id) REFERENCES template_version (academy_id, id),

    CONSTRAINT ck_seat_position
        CHECK (row_idx > 0 AND col_idx > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE repeat_group (
    id BINARY(16) NOT NULL,
    academy_id BIGINT NOT NULL,

    repeat_type VARCHAR(10) NOT NULL,
    repeat_until DATE NOT NULL,
    lock_version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_repeat_group_academy_id (academy_id, id),

    CONSTRAINT fk_repeat_group_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id),

    CONSTRAINT ck_repeat_group_type
        CHECK (repeat_type IN ('DAILY', 'WEEKLY'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE course_session (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    classroom_id BIGINT NOT NULL,

    -- 회차 생성 시 최신 버전. 새 버전이 생기면 예약 오픈 전 회차만 UPDATE
    template_version_id BIGINT NOT NULL,
    repeat_group_id BINARY(16) NULL,

    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,
    reservation_open_at DATETIME(6) NOT NULL,
    reservation_close_at DATETIME(6) NOT NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    -- 예약·차단이 회차의 현재 버전을 가리키는지 확인하는 FK 대상.
    -- 예약이 있으면 template_version_id를 바꿀 수 없다.
    UNIQUE KEY uk_session_academy_id_version (academy_id, id, template_version_id),
    KEY idx_session_course_starts (academy_id, course_id, starts_at),
    KEY idx_session_classroom_starts (academy_id, classroom_id, starts_at),
    KEY idx_session_version_open (academy_id, template_version_id, reservation_open_at),
    KEY idx_session_repeat (academy_id, repeat_group_id, starts_at),
    -- 관리자 수업 목록(ADM-03, 1차): 학원별 회차를 시작 시각순으로 (2026-12-16 강현 확인)
    KEY idx_session_academy_starts (academy_id, starts_at),

    CONSTRAINT fk_session_course_tenant
        FOREIGN KEY (academy_id, course_id) REFERENCES course (academy_id, id),

    CONSTRAINT fk_session_classroom_tenant
        FOREIGN KEY (academy_id, classroom_id) REFERENCES classroom (academy_id, id),

    CONSTRAINT fk_session_version_tenant
        FOREIGN KEY (academy_id, template_version_id) REFERENCES template_version (academy_id, id),

    CONSTRAINT fk_session_repeat_tenant
        FOREIGN KEY (academy_id, repeat_group_id) REFERENCES repeat_group (academy_id, id),

    CONSTRAINT ck_session_time
        CHECK (
            ends_at > starts_at
            AND reservation_open_at < reservation_close_at
            AND reservation_close_at <= starts_at
        )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE blocked_seat (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    template_version_id BIGINT NOT NULL,
    seat_id BIGINT NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_blocked_session_seat (session_id, seat_id),

    CONSTRAINT fk_blocked_session_version
        FOREIGN KEY (academy_id, session_id, template_version_id)
        REFERENCES course_session (academy_id, id, template_version_id),

    CONSTRAINT fk_blocked_seat_version
        FOREIGN KEY (academy_id, template_version_id, seat_id)
        REFERENCES seat (academy_id, version_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE reservation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    template_version_id BIGINT NOT NULL,
    seat_id BIGINT NOT NULL,
    reserved_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    UNIQUE KEY uk_reservation_session_seat (session_id, seat_id),
    UNIQUE KEY uk_reservation_session_user (session_id, user_id),
    KEY idx_reservation_user (academy_id, user_id, session_id),

    CONSTRAINT fk_reservation_session_version
        FOREIGN KEY (academy_id, session_id, template_version_id)
        REFERENCES course_session (academy_id, id, template_version_id),

    CONSTRAINT fk_reservation_seat_version
        FOREIGN KEY (academy_id, template_version_id, seat_id)
        REFERENCES seat (academy_id, version_id, id),

    CONSTRAINT fk_reservation_student_tenant
        FOREIGN KEY (academy_id, user_id) REFERENCES student (academy_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE banner (
    id BIGINT NOT NULL AUTO_INCREMENT,
    academy_id BIGINT NOT NULL,

    pc_image_key VARCHAR(255) NOT NULL,
    mobile_image_key VARCHAR(255) NOT NULL,
    link_url VARCHAR(500) NULL,
    sort_order TINYINT NOT NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    CONSTRAINT fk_banner_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;


CREATE TABLE audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT,

    -- 학원 생성 등 슈퍼어드민 작업은 NULL
    academy_id BIGINT NULL,
    -- 탈퇴(hard delete) 후에도 기록을 남기기 위해 FK를 두지 않는다
    actor_user_id BIGINT NOT NULL,

    action VARCHAR(50) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    api_path VARCHAR(255) NOT NULL,
    target_type VARCHAR(50) NULL,
    target_id VARCHAR(50) NULL,

    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    KEY idx_audit_academy_created (academy_id, created_at),
    KEY idx_audit_actor_created (actor_user_id, created_at),

    CONSTRAINT fk_audit_academy
        FOREIGN KEY (academy_id) REFERENCES academy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
