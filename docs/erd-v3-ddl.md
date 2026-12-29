# SeatOps 3차 ERD (DDL)

> 작성: 2026-12-13 · 기준: 강현 2차 DDL(22개 테이블) + 팀 합의 반영
> 상태: 6절 DDL을 Flyway `V2__erd_v3.sql`로 옮겼다. 이후 변경은 새 V 파일로 하고 이 문서도 함께 고친다.

## 0. V3 변경 (2026-12-28, `V3__rename_columns.sql`)

아래 1~6절은 V2 시점 기록이다. 지금 스키마는 아래 변경을 더한 것이다.

- PK `id` → `{테이블}_id` (`student`는 `user_id` 그대로)
- `users.login_id`·`password_hash` → `username`·`password`, `admin_invitation.login_id` → `username`
- `seat.version_id` → `template_version_id`, `template_version.template_id` → `seat_template_id`, `blocked_seat`·`reservation`의 `session_id` → `course_session_id`
- `name_active` 컬럼 삭제. 이름 중복은 함수 인덱스 `(…, name, (IF(deleted_at IS NULL, 1, NULL)))`가 막는다
- `classroom.active_template_id` 삭제 → `seat_template.is_default`. 강의실당 기본 템플릿 1개(`uk_template_default`). 기본 변경은 해제 → flush → 지정
- `repeat_group.updated_at` 추가

## 1. 2차 대비 변경점

| 구분 | 2차(강현) | 3차 | 근거 |
|---|---|---|---|
| 좌석 배치 | 회차마다 칸 복사(`session_cell`) | **템플릿 버전 참조**(`template_version` + `seat`), 회차는 `template_version_id`만 가짐 | 팀 합의. F38(오픈 전 회차는 최신 템플릿을 따라감) 유지 |
| 템플릿 | 교실당 여러 개 + 칸 종류 | **유지**. 칸 종류(통로·TV·기둥 등)는 `layout_json`에, 예약 가능한 좌석만 `seat` 행으로 둠 | 2차의 장점 유지 |
| `course.grade` | 삭제 | **복원** | 수업 생성 때 학년 받음(팀 확인) |
| 가입 코드 | `course_code`(해시 + 암호문) | **`course.join_code CHAR(8)` 평문 + UNIQUE**, 삭제·비활성화 시 NULL | 공유용 값이라 암호화 불필요 |
| 인증 데이터 | `email_verification`, `refresh_token` 테이블, `users`에 실패 횟수·잠금 컬럼 | **삭제 → Redis** | 팀 합의 |
| 회원 탈퇴 | `users.deleted_at` | **삭제, hard delete** | 팀 합의 |
| `audit_log.actor_user_id` | users FK 있음 | **FK 제거** | hard delete와 충돌 |
| 이름 중복 | 없음 | **`name_active` 계산 컬럼 + UNIQUE** (과목·강사·수업명·교실·템플릿) | 1차 방식 유지 |
| 좌석 칸만 예약 | `cell_type='SEAT'` 고정 컬럼 + 4컬럼 FK | **제거**. `seat` 테이블에 좌석만 있으므로 불필요 | 1차 방식 유지 |
| 테넌트 격리 | `(academy_id, id)` + 복합 FK | **유지** | 2차의 장점 |
| `admin_invitation` | 있음 | **유지** (아래 4절 아이디 규칙 추가) | 초대 대기 아이디를 DB로 조회해야 함 |
| `user_consent` | 있음 | **유지**. 법정대리인 동의는 추후 추가 | 팀 합의 |
| 예약·차단 좌석의 버전 | 없음 | **`reservation`·`blocked_seat`에 `template_version_id` + 3컬럼 복합 FK** | 회차 버전과 좌석 버전이 다르면 DB가 거부. 예약이 있는 회차의 버전 변경도 DB가 막음 (Antigravity 검토, 2026-12-13) |
| 템플릿 수정 | - | **항상 새 버전 생성**, 덮어쓰기 없음 | 덮어쓰기는 차단 좌석 FK·배치 캐시와 충돌 |

결과: 22개 → **19개 테이블**
- 삭제: `email_verification`, `refresh_token`, `course_code`, `template_cell`, `session_cell`
- 추가: `template_version`, `seat`

## 2. 구현 규칙

- **JPA 매핑**: 복합 FK는 Flyway DDL에만 둔다. 엔티티는 단일 ID로 연관을 매핑한다(`academy_id` 중복 매핑으로 생기는 Repeated column 문제 회피). 학원 일치 검사는 DB가 최종으로 막는다.
- **템플릿 저장**:
  - 템플릿을 고치면 **항상 새 버전**(`version_no + 1`)을 만든다. 기존 버전은 고치지 않는다(덮어쓰기 없음). 그래서 `layout:{templateVersionId}` 캐시를 길게 둬도 된다.
  - 같은 트랜잭션에서 아래 순서로 오픈 전 회차를 새 버전으로 옮긴다. 동시 템플릿 수정은 `seat_template.lock_version`으로 막는다.
    1. 그 템플릿의 **모든 버전**을 쓰는 오픈 전 회차를 잠근다: `SELECT ... FROM course_session WHERE academy_id = ? AND template_version_id IN (그 템플릿의 버전들) AND reservation_open_at > NOW() ORDER BY id FOR UPDATE`. 잠근 뒤에는 새 예약·차단이 끼어들 수 없다.
    2. 잠근 회차 중 **예약이 있는 회차는 대상에서 뺀다**(`SELECT ... FROM reservation ... FOR SHARE`). 그 회차는 옛 버전을 계속 쓴다. 빼지 않으면 UPDATE가 FK 오류(1451)로 실패해 트랜잭션 전체가 롤백된다.
    3. 대상 회차의 `blocked_seat`을 **`FOR UPDATE`로 읽는다**. 일반 `SELECT`는 REPEATABLE READ 스냅샷이라 방금 커밋된 차단을 못 보고, 뒤의 DELETE가 그 차단까지 지운다.
    4. 3에서 읽은 차단을 PK로 지우고, 회차의 `template_version_id`를 UPDATE하고, 같은 `seat_number`의 새 버전 좌석으로 다시 넣는다. 새 버전에 없는 좌석의 차단은 버리고, 버린 좌석을 관리자 응답에 알린다.
  - 예약이 생긴 회차는 `template_version_id`를 바꿀 수 없다(DB FK가 최종으로 막음).
- **회차와 템플릿**: 회차의 템플릿이 그 회차 교실에 속하는지는 서비스에서 검사한다.
- **예약·차단 좌석**: `reservation`·`blocked_seat`의 `template_version_id`는 회차의 현재 버전을 넣는다. 좌석이 그 버전 소속인지는 DB(복합 FK)가 최종으로 막는다.
- **동시 예약**: Redis 가드(`seat-guard:{sessionId}:{seatId}`)로 먼저 거르고, 최종 판정은 `UNIQUE(session_id, seat_id)`, `UNIQUE(session_id, user_id)`로 한다. Redis 장애 시 DB 경로로 처리한다.
- **회원 탈퇴(hard delete)**: `reservation` → `enrollment` → `user_consent` → `student` → `users` 순서로 서비스에서 삭제한다. 예정된 예약이 있으면 학생 본인 탈퇴는 막고, 관리자 강제 탈퇴는 예약을 자동 취소한다.
- **soft delete 테이블**: subject, instructor, course, classroom, seat_template. 삭제 시 `deleted_at`을 채우면 `name_active`가 NULL이 되어 같은 이름을 다시 쓸 수 있다. course를 삭제하면 `join_code`도 NULL로 만든다.

## 3. Redis 키

| 키 | 값 | TTL |
|---|---|---|
| `refresh:{userId}:{sid}` | 그 기기(세션)의 **현재** 리프레시 토큰 SHA-256. `sid`는 로그인할 때 만들고 재발급해도 그대로다 | 14일 (재발급할 때마다 다시 14일) |
| `refresh-sessions:{userId}` | 그 사용자의 `sid` 목록(Set). 모든 기기를 끊을 때 쓴다 | 14일 (로그인·재발급할 때마다 다시 14일) |
| `verify:{purpose}:{email}` | 인증번호 6자리 (purpose: SIGNUP / FIND_LOGIN_ID / PASSWORD_RESET / CHANGE_EMAIL) | 5분. 재발송은 3분 간격(남은 TTL로 판단) |
| `verify-fail:{purpose}:{email}` | 인증번호 틀린 횟수 (확인 API와 최종 요청이 함께 셈, 5회면 번호 삭제) | 5분 |
| `verify-daily:{email}` | 오늘 보낸 인증번호 개수 (이메일당 하루 5회) | 다음 날 00:00 |
| `login-fail:{loginId}` | 연속 실패 횟수 | 30분 |
| `login-lock:{loginId}` | 잠금 표시 (5회 실패 시) | 30분 |
| `seat-guard:{sessionId}:{seatId}` | 진행 중 요청 표시 | 3~5초 |
| `layout:{templateVersionId}` | 배치 캐시 | 버전은 불변이라 길게 |
| `join-code-fail:ip:{ip}` · `join-code-fail:user:{userId}` | 수업 코드 틀린 횟수 (가입 전 IP, 가입 후 사용자) | 10분 (5회 틀리면 차단) |
| `academy-theme:{academyId}` | 학원 화면 정보 캐시 (이름·로고·배너) | 없음 (로고·배너·학원 이름 변경 시 삭제) |

키별 흐름과 쓰는 API는 옵시디언 `02 설계/Redis 키 명세`에 있다. (2026-12-16 API 명세 승인과 함께 추가)

## 4. 아이디(login_id) 중복 규칙

아래 두 곳에서 `users.login_id`와 **유효한 초대**(`used_at IS NULL AND expires_at > now`)의 `login_id`를 함께 검사한다.
- 슈퍼어드민이 초대를 보낼 때
- 학생 가입과 아이디 중복 확인

만료된 초대의 아이디는 다시 쓸 수 있다. 같은 순간에 요청이 겹치면 `users`의 UNIQUE가 최종으로 막고, 초대 수락 화면에서 원장이 아이디를 다시 고른다.

## 5. 보류 (추후 추가)

- 법정대리인 동의: `student.birth_date`, `user_consent`에 `agreed_by`·`guardian_name`·`guardian_phone`·`verified_at` 추가 예정
- 학원 테마 색(`academy.theme_color`)

## 6. DDL

```sql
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
```
