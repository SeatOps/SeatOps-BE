-- ERD 클라우드 최신 설계에 맞춘다. 출시 전이라 컬럼 이름 변경·삭제를 허용한다.
-- FK는 컬럼 이름을 따라간다. CHECK·복합 FK는 그대로다.

-- 1. soft delete 이름 중복: 생성 컬럼을 지운다(함수 인덱스는 5절에서 다시 만든다)
ALTER TABLE subject DROP INDEX uk_subject_name_active, DROP COLUMN name_active;
ALTER TABLE instructor DROP INDEX uk_instructor_name_active, DROP COLUMN name_active;
ALTER TABLE course DROP INDEX uk_course_name_active, DROP COLUMN name_active;
ALTER TABLE classroom DROP INDEX uk_classroom_name_active, DROP COLUMN name_active;
ALTER TABLE seat_template DROP INDEX uk_template_name_active, DROP COLUMN name_active;

-- 2. 기본 템플릿: classroom 의 포인터 대신 seat_template.is_default
ALTER TABLE seat_template
    ADD COLUMN is_default BOOLEAN NOT NULL DEFAULT FALSE COMMENT '기본 템플릿 여부' AFTER lock_version;

UPDATE seat_template t
    JOIN classroom c ON c.academy_id = t.academy_id AND c.active_template_id = t.id
SET t.is_default = TRUE;

ALTER TABLE classroom DROP FOREIGN KEY fk_classroom_active_template;
ALTER TABLE classroom DROP INDEX idx_classroom_active_template, DROP COLUMN active_template_id;

-- 3. 반복 묶음 동시 수정 감지
ALTER TABLE repeat_group ADD COLUMN updated_at DATETIME(6) NULL;
UPDATE repeat_group SET updated_at = created_at;
ALTER TABLE repeat_group MODIFY COLUMN updated_at DATETIME(6) NOT NULL;

-- 4. 컬럼·인덱스 이름
ALTER TABLE academy RENAME COLUMN id TO academy_id;

ALTER TABLE users
    RENAME COLUMN id TO user_id,
    RENAME COLUMN login_id TO username,
    RENAME COLUMN password_hash TO `password`,
    RENAME INDEX uk_users_login_id TO uk_users_username;

ALTER TABLE admin_invitation
    RENAME COLUMN id TO admin_invitation_id,
    RENAME COLUMN login_id TO username,
    RENAME INDEX idx_admin_invitation_login_id TO idx_admin_invitation_username;

ALTER TABLE user_consent RENAME COLUMN id TO user_consent_id;
ALTER TABLE subject RENAME COLUMN id TO subject_id;
ALTER TABLE instructor RENAME COLUMN id TO instructor_id;
ALTER TABLE course RENAME COLUMN id TO course_id;
ALTER TABLE enrollment RENAME COLUMN id TO enrollment_id;
ALTER TABLE classroom RENAME COLUMN id TO classroom_id;
ALTER TABLE seat_template RENAME COLUMN id TO seat_template_id;

ALTER TABLE template_version
    RENAME COLUMN id TO template_version_id,
    RENAME COLUMN template_id TO seat_template_id;

ALTER TABLE seat
    RENAME COLUMN id TO seat_id,
    RENAME COLUMN version_id TO template_version_id;

ALTER TABLE repeat_group RENAME COLUMN id TO repeat_group_id;
-- course_session 은 INPLACE 이름 변경이 안 되고, COPY 는 FK 가 걸려 있으면 거부된다. 참조 FK 를 떼었다가 아래에서 다시 건다.
ALTER TABLE blocked_seat DROP FOREIGN KEY fk_blocked_session_version;
ALTER TABLE reservation DROP FOREIGN KEY fk_reservation_session_version;
ALTER TABLE course_session RENAME COLUMN id TO course_session_id;

ALTER TABLE blocked_seat
    RENAME COLUMN id TO blocked_seat_id,
    RENAME COLUMN session_id TO course_session_id;

ALTER TABLE reservation
    RENAME COLUMN id TO reservation_id,
    RENAME COLUMN session_id TO course_session_id;

ALTER TABLE blocked_seat
    ADD CONSTRAINT fk_blocked_session_version
        FOREIGN KEY (academy_id, course_session_id, template_version_id)
        REFERENCES course_session (academy_id, course_session_id, template_version_id);
ALTER TABLE reservation
    ADD CONSTRAINT fk_reservation_session_version
        FOREIGN KEY (academy_id, course_session_id, template_version_id)
        REFERENCES course_session (academy_id, course_session_id, template_version_id);

ALTER TABLE banner RENAME COLUMN id TO banner_id;
ALTER TABLE audit_log RENAME COLUMN id TO audit_log_id;

-- 5. 삭제 안 된 것끼리만 유일
ALTER TABLE subject ADD UNIQUE KEY uk_subject_name_active (academy_id, name, (IF(deleted_at IS NULL, 1, NULL)));
ALTER TABLE instructor ADD UNIQUE KEY uk_instructor_name_active (academy_id, name, (IF(deleted_at IS NULL, 1, NULL)));
ALTER TABLE course ADD UNIQUE KEY uk_course_name_active (academy_id, name, (IF(deleted_at IS NULL, 1, NULL)));
ALTER TABLE classroom ADD UNIQUE KEY uk_classroom_name_active (academy_id, name, (IF(deleted_at IS NULL, 1, NULL)));
ALTER TABLE seat_template
    ADD UNIQUE KEY uk_template_name_active (classroom_id, name, (IF(deleted_at IS NULL, 1, NULL))),
    ADD UNIQUE KEY uk_template_default (classroom_id, (IF(is_default = 1 AND deleted_at IS NULL, 1, NULL)));
