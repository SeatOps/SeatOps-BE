# ERD 설계 (초안)

> 상태: 설계 결정 완료 (2026-12-12). 팀 검토 전. 동시 예약 방식은 잠정
> 기준: 노션 `통합 기능명세서`(F01~F53), `rbac-design.md`, `seat-template-design.md`
> 대체: `enrollment-design.md`(반 코드 설계안) 중 통합 명세와 다른 부분은 이 문서를 따른다.

---

## 0. 한눈에 보기

**학원 하나가 데이터를 나누는 기준이고, 학생은 수업명을 수강하고, 회차의 좌석을 예약한다.**

```
학원(academy)
 ├─ 계정(users) ── 학생 정보(student)
 ├─ 과목(subject) ── 수업명(course) ── 회차(course_session) ── 예약(reservation)
 │                     │  └ 강사(instructor)      └ 막은 좌석(blocked_seat)
 │                     └ 수강(enrollment)
 ├─ 교실(classroom) ── 배치 버전(classroom_layout) ── 좌석(seat)
 └─ 배너(banner)
```

| 용어 | 테이블 | 예시 |
|---|---|---|
| 학원 | `academy` | 시대원 영통 |
| 계정 | `users` | 슈퍼어드민·관리자·학생 모두 |
| 학생 정보 | `student` | 출결번호 1234, 학부모 010-... |
| 과목 | `subject` | 국어 |
| 수업명 | `course` | 고3 신영균T 수능국어 (otp = `join_code`) |
| 회차 | `course_session` | 12/06(토) 13:30 |
| 강사 | `instructor` | 신영균 |
| 교실(템플릿) | `classroom` | 601호 |
| 배치 버전 | `classroom_layout` | 601호의 3번째 배치 |
| 좌석 | `seat` | 12번 |
| 회차별 막은 좌석 | `blocked_seat` | 12/06 회차의 12번 |
| 수강 | `enrollment` | 홍길동 → 수능국어 |
| 예약 | `reservation` | 홍길동, 12/06 회차, 12번 |
| 배너 | `banner` | 메인 슬라이드 1번 |
| 감사 로그 | `audit_log` | 슈퍼어드민의 대행 작업 기록 |

---

## 1. ERD

```mermaid
erDiagram
    academy ||--o{ users : "소속"
    users ||--o| student : "학생이면 1:1"
    academy ||--o{ subject : ""
    academy ||--o{ instructor : ""
    subject ||--o{ course : ""
    instructor ||--o{ course : "담당"
    course ||--o{ course_session : "회차"
    course ||--o{ enrollment : ""
    student ||--o{ enrollment : "수강"
    academy ||--o{ classroom : ""
    classroom ||--o{ classroom_layout : "버전"
    classroom_layout ||--o{ seat : ""
    classroom ||--o{ course_session : "교실"
    classroom_layout ||--o{ course_session : "참조 버전"
    course_session ||--o{ blocked_seat : ""
    seat ||--o{ blocked_seat : ""
    course_session ||--o{ reservation : ""
    seat ||--o{ reservation : ""
    student ||--o{ reservation : "예약"
    academy ||--o{ banner : ""
    academy ||--o{ audit_log : ""

    academy {
        bigint id PK
        varchar name
        varchar status "ACTIVE/SUSPENDED"
        varchar logo_key "nullable"
        varchar theme_color "nullable, 후순위"
    }
    users {
        bigint id PK
        bigint academy_id FK "슈퍼어드민은 NULL"
        varchar role "SUPER_ADMIN/ACADEMY_ADMIN/STUDENT"
        varchar status "PENDING/ACTIVE/SUSPENDED"
        varchar login_id UK
        varchar password "초대 수락 전 NULL"
        varchar name
        varchar email
        datetime email_verified_at
    }
    student {
        bigint user_id PK,FK
        bigint academy_id FK
        char attendance_number
        varchar student_phone
        varchar parent_phone
    }
    course {
        bigint id PK
        bigint academy_id FK
        bigint subject_id FK
        bigint instructor_id FK
        varchar grade
        varchar name
        char join_code UK "nullable"
        datetime deleted_at
    }
    course_session {
        bigint id PK
        bigint academy_id FK
        bigint course_id FK
        bigint classroom_id FK
        bigint layout_id FK
        datetime starts_at
        datetime ends_at
        datetime reservation_open_at
        datetime reservation_close_at
        char repeat_group_id "nullable"
    }
    classroom {
        bigint id PK
        bigint academy_id FK
        varchar name
        bigint lock_version
        datetime deleted_at
    }
    classroom_layout {
        bigint id PK
        bigint classroom_id FK
        int version_no
        json layout_json
        char content_hash
    }
    seat {
        bigint id PK
        bigint layout_id FK
        varchar seat_number
        int row_idx
        int col_idx
    }
    reservation {
        bigint id PK
        bigint academy_id FK
        bigint session_id FK
        bigint user_id FK
        bigint seat_id FK
        datetime reserved_at
    }
```

---

## 2. 공통 규칙

- **PK**: 모두 `BIGINT AUTO_INCREMENT`.
- **시각 컬럼**: `DATETIME(6)`, 이름은 `~_at`. 모든 테이블에 `created_at`, 수정되는 테이블에는 `updated_at`.
- **enum**: `VARCHAR(20)` + JPA `@Enumerated(EnumType.STRING)`. MySQL `ENUM` 타입은 값 추가 때 테이블 변경이 필요해서 쓰지 않는다.
- **학원 격리**: 업무 테이블은 `academy_id NOT NULL`을 갖는다. 부모를 거쳐서만 접근하는 `classroom_layout`, `seat`, `blocked_seat`는 갖지 않는다. 서비스가 모든 조회·수정에서 학원을 확인하고, 다른 학원이면 404 (rbac-design.md 4장).
- **soft delete**: `subject`, `instructor`, `course`, `classroom`은 `deleted_at`을 기록한다. 지난 회차·예약 기록이 이 행들을 가리키기 때문이다.
- **삭제되지 않은 행끼리만 이름 중복 금지**: MySQL은 조건부 유니크가 없어서 계산 컬럼에 유니크를 건다.

```sql
name_active VARCHAR(50) AS (IF(deleted_at IS NULL, name, NULL)) STORED,
UNIQUE KEY uk_subject_name (academy_id, name_active)
```

---

## 3. 테이블 상세

### 3-1. 학원 · 계정

**academy** — 학원(테넌트). 슈퍼어드민이 등록한다(F01).

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| name | VARCHAR(50) | NOT NULL, UNIQUE | 학원 이름 |
| status | VARCHAR(20) | NOT NULL | `ACTIVE` / `SUSPENDED`. 정지되면 소속 계정 로그인 차단 |
| logo_key | VARCHAR(255) | NULL | 로고 이미지 저장 키(F49). 없으면 기본 로고 |
| theme_color | CHAR(7) | NULL | 사이트 대표 색 `#18b2ae`(F50, 후순위) |

**users** — 모든 계정. 로그인과 권한만 맡는다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | JWT `sub` |
| academy_id | BIGINT | FK, NULL | 슈퍼어드민만 NULL |
| role | VARCHAR(20) | NOT NULL | `SUPER_ADMIN` / `ACADEMY_ADMIN` / `STUDENT` |
| status | VARCHAR(20) | NOT NULL | `PENDING` / `ACTIVE` / `SUSPENDED` |
| suspended_reason | VARCHAR(20) | NULL | `LEAVE`(휴원) / `RESTRICTED` / `ETC`. 정지일 때만 |
| login_id | VARCHAR(30) | NOT NULL, UNIQUE | 서비스 전체에서 유일 |
| password | VARCHAR(255) | NULL | bcrypt. 관리자가 초대 링크로 비밀번호를 정하기 전에는 NULL |
| name | VARCHAR(50) | NOT NULL | |
| email | VARCHAR(100) | NOT NULL | |
| email_verified_at | DATETIME(6) | NULL | 이메일 인증 시각. NULL이면 미인증 |

- `UNIQUE(academy_id, email)`: 학원 안에서 이메일 중복 금지. 다른 학원에는 같은 이메일 허용(한 사람 = 한 학원 계정).
- 상태 의미
  - 학생 `PENDING`: 가입 신청 후 승인 대기. 로그인은 되지만 수업 조회·예약은 막힌다(`rbac-design.md` 3장).
  - 관리자 `PENDING`: 초대 메일 발송 후 비밀번호 설정 전.
- 탈퇴·가입 거절은 행을 실제로 지운다(hard delete). `student`, `enrollment`, `reservation`도 함께 지운다.

**student** — 학생 전용 정보. `users`와 PK를 공유한다(`@OneToOne` + `@MapsId`).

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| user_id | BIGINT | PK, FK → users.id | |
| academy_id | BIGINT | FK, NOT NULL | 출결번호 중복 검사용 |
| attendance_number | CHAR(4) | NOT NULL | 숫자 4자리 |
| student_phone | VARCHAR(20) | NOT NULL | |
| parent_phone | VARCHAR(20) | NOT NULL | 학부모 전화번호 |

- `UNIQUE(academy_id, attendance_number)`
- 학년은 저장하지 않는다. 화면에는 수강 중인 수업명의 학년을 보여준다.

### 3-2. 수업 정보

**subject** — 과목(F27~F29). `id, academy_id, name VARCHAR(30), deleted_at`
- `UNIQUE(academy_id, name_active)`
- 삭제 조건: 삭제되지 않은 수업명이 0개일 때만.

**instructor** — 강사(F30·F31). `id, academy_id, name VARCHAR(30), deleted_at`
- `UNIQUE(academy_id, name_active)`
- 삭제 조건: 삭제되지 않은 수업명이 이 강사를 쓰지 않을 때만.

**course** — 수업명. 학생이 수강하는 단위(F32~F35).

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| academy_id | BIGINT | FK, NOT NULL | |
| subject_id | BIGINT | FK, NOT NULL | |
| instructor_id | BIGINT | FK, NOT NULL | 회차가 아니라 수업명에 연결 |
| grade | VARCHAR(20) | NOT NULL | `MIDDLE` / `HIGH1` / `HIGH2` / `HIGH3` / `COMMON` |
| name | VARCHAR(100) | NOT NULL | 고3 신영균T 수능국어 |
| join_code | CHAR(8) | NULL, UNIQUE | otp. 하이픈 없이 저장, 화면에서 `XXXX-XXXX` |
| deleted_at | DATETIME(6) | NULL | |

- `join_code`: 대문자 영문+숫자 8자리, `0 O 1 I L` 제외. 서비스 전체에서 유일(코드 하나로 학원까지 정해짐).
  - 재발급: 새 값으로 UPDATE → 이전 값은 즉시 무효.
  - 삭제: soft delete + `join_code = NULL` → 그 코드로 가입 불가.
- `UNIQUE(academy_id, name_active)`: 삭제되지 않은 수업명끼리 이름 중복 금지.
- `INDEX(academy_id, subject_id)`: 과목별 목록.

**enrollment** — 수강(학생 ↔ 수업명). otp로만 생긴다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| academy_id | BIGINT | FK, NOT NULL | |
| user_id | BIGINT | FK → student.user_id | |
| course_id | BIGINT | FK → course.id | |
| created_at | DATETIME(6) | NOT NULL | 수강 시작 시각 |

- `UNIQUE(user_id, course_id)`: 같은 코드를 두 번 넣어도 한 번만.
- `INDEX(course_id)`: 수업명별 학생 목록, 학생 목록 수업명 필터(F24).
- 학생 본인 삭제(F16): 그 수업명의 **예정된 예약**이 있으면 거절.

### 3-3. 교실 · 템플릿

**classroom** — 교실. 템플릿과 1:1.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| academy_id | BIGINT | FK, NOT NULL | |
| name | VARCHAR(50) | NOT NULL | |
| lock_version | BIGINT | NOT NULL | 동시 저장 방지(`@Version`). 다르면 409 |
| deleted_at | DATETIME(6) | NULL | |

- `UNIQUE(academy_id, name_active)`: 삭제된 이름은 재사용 가능.
- 삭제 조건: 끝나지 않은 회차가 쓰지 않을 때만.

**classroom_layout** — 배치 버전. 예약이 열린 회차가 쓰는 버전은 절대 바뀌지 않는다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | Redis 캐시 키 `layout:{id}` |
| classroom_id | BIGINT | FK, NOT NULL | |
| version_no | INT | NOT NULL | 1, 2, 3… |
| layout_json | JSON | NOT NULL | 격자 전체(seat-template-design.md 형식) |
| content_hash | CHAR(64) | NOT NULL | 정렬한 JSON의 SHA-256. "변경 없음" 판정 |
| row_count | TINYINT | NOT NULL | 세로 칸 수(1~30) |
| col_count | TINYINT | NOT NULL | 가로 칸 수(1~30) |
| seat_count | SMALLINT | NOT NULL | 1~300. 목록 카드 표시용 |

- `UNIQUE(classroom_id, version_no)`
- 교실의 최신 버전 = `version_no`가 가장 큰 행.

**seat** — 예약 가능한 좌석만 행으로 둔다(통로·TV 등은 JSON에만).

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| layout_id | BIGINT | FK, NOT NULL | |
| seat_number | VARCHAR(10) | NOT NULL | `12`. 교실 이름은 넣지 않음 |
| row_idx | TINYINT | NOT NULL | 격자 위치 |
| col_idx | TINYINT | NOT NULL | 격자 위치 |

- `UNIQUE(layout_id, seat_number)`, `UNIQUE(layout_id, row_idx, col_idx)`
- 덮어쓸 때는 위치 기준으로 비교해 바뀐 좌석만 추가·삭제한다(`seat_id` 유지).

### 3-4. 회차 · 예약

**course_session** — 회차. 날짜가 있는 한 번의 수업.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| academy_id | BIGINT | FK, NOT NULL | |
| course_id | BIGINT | FK, NOT NULL | |
| classroom_id | BIGINT | FK, NOT NULL | |
| layout_id | BIGINT | FK, NOT NULL | 쓰는 배치 버전 |
| starts_at / ends_at | DATETIME(6) | NOT NULL | |
| reservation_open_at / reservation_close_at | DATETIME(6) | NOT NULL | |
| repeat_group_id | CHAR(36) | NULL | 반복 등록으로 함께 만든 회차 묶음(UUID). 1회 등록이면 NULL |

- 제약(CHECK): `starts_at < ends_at`, `reservation_open_at < reservation_close_at`, `reservation_close_at <= starts_at`
- 인덱스
  - `INDEX(academy_id, starts_at)`: 관리자 수업 목록(F42)
  - `INDEX(course_id, starts_at)`: 내 수업 목록(F10), 다음 수업 표시(F11)
  - `INDEX(classroom_id, reservation_open_at)`: 새 배치 버전 생길 때 오픈 전 회차 UPDATE
  - `INDEX(repeat_group_id, starts_at)`: "이 회차와 이후 전체" 수정·삭제
- 배치 고정 규칙
  1. 회차를 만들 때 `layout_id` = 교실의 최신 버전.
  2. 템플릿 저장 결과가 "새 버전 생성"이면 `UPDATE course_session SET layout_id = 새 버전 WHERE classroom_id = ? AND reservation_open_at > NOW()`.
  3. "덮어쓰기"면 버전 ID가 그대로라 할 일 없음.
- 수정 불가: 예약이 1건이라도 있거나 종료된 회차(F44).
- 삭제 불가: 예약이 1건이라도 있거나 진행 중·종료된 회차(F45). 휴강은 예약을 먼저 취소한 뒤 삭제.

**blocked_seat** — 회차별로 막은 좌석. `id, session_id, seat_id`
- `UNIQUE(session_id, seat_id)`
- `seat_id`는 그 회차의 `layout_id`에 속한 좌석이어야 한다(서비스 검증).

**reservation** — 예약. 취소하면 행을 지운다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| academy_id | BIGINT | FK, NOT NULL | |
| session_id | BIGINT | FK, NOT NULL | |
| user_id | BIGINT | FK → student.user_id | |
| seat_id | BIGINT | FK, NOT NULL | |
| reserved_at | DATETIME(6) | NOT NULL | 예약자 조회 기본 정렬(F46) |

- `UNIQUE(session_id, seat_id)`: 한 좌석에 한 명. **동시 예약의 최종 안전장치.**
- `UNIQUE(session_id, user_id)`: 한 회차에 한 좌석.
- `INDEX(user_id)`: 내 예약 조회, 탈퇴·수강 삭제 전 예정 예약 확인.
- 좌석 변경(F14·F47): `seat_id`만 UPDATE. 충돌은 유니크 제약이 막는다.
- 동시 예약 처리: 비관적 락(`SELECT ... FOR UPDATE`)을 쓰지 않고 **유니크 제약이 최종 판정**한다. 중복 키 오류(`DataIntegrityViolationException`)를 받으면 "이미 예약된 좌석입니다"로 응답한다. 이유: k6에서 예약 오픈 순간 병목이 DB 커넥션 대기였고, 락 대기를 없애 커넥션 점유 시간을 줄인다. 예약 담당 팀원 의견에 따라 바뀔 수 있으며, 적용 후 k6로 다시 측정한다.

### 3-5. 사이트 설정 · 운영

**banner** — 메인 배너(F49). 학원당 최대 5장(서비스 검증).

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| academy_id | BIGINT | FK, NOT NULL | |
| pc_image_key | VARCHAR(255) | NOT NULL | |
| mobile_image_key | VARCHAR(255) | NOT NULL | |
| link_url | VARCHAR(500) | NULL | |
| sort_order | TINYINT | NOT NULL | 노출 순서 |

**audit_log** — 슈퍼어드민이 학원을 대신해 쓰기 작업을 할 때 기록(rbac-design.md 4장).

| 컬럼 | 타입 | 설명 |
|---|---|---|
| id | BIGINT | PK |
| academy_id | BIGINT | 어느 학원에서 |
| actor_user_id | BIGINT | 누가(FK 없음: 계정이 지워져도 기록 유지) |
| http_method, api_path | VARCHAR | 어떤 API로 |
| target_id | VARCHAR(50) | 무엇을 |
| created_at | DATETIME(6) | 언제 |

- `INDEX(academy_id, created_at)`

---

## 4. DB에 두지 않는 것 (Redis)

| 데이터 | 키 예시 | 만료 |
|---|---|---|
| 리프레시 토큰 | `refresh:{userId}:{sid}`, `refresh-sessions:{userId}` | 토큰 만료와 같음 |
| 이메일 인증번호 | `email-code:{email}` | 5분 |
| 관리자 초대 토큰 | `invite:{token}` | 72시간 |
| 로그인 실패 횟수 | `login-fail:{loginId}` | 30분(5회 실패 시 잠금) |
| otp 오입력 횟수 | `join-code-fail:{ip 또는 userId}` | 짧게(값 미정) |
| 배치 캐시 | `layout:{layoutId}` | 없음(덮어쓸 때 삭제) |
| 학원 테마 캐시 | `academy-theme:{academyId}` | 없음(변경 시 삭제) |

Redis는 AOF `appendfsync everysec`로 켜고, 데이터 폴더를 EC2 볼륨에 연결한다.

---

## 5. ver01에서 바뀐 것

| ver01 | ver02 | 이유 |
|---|---|---|
| 학원 구분 없음 | 업무 테이블에 `academy_id` | 멀티테넌트 |
| `subject.name` 전체 유일 | 학원 안에서 유일 | 학원마다 같은 과목명 |
| `user.attendance_number` 전체 유일 | `student`로 이동, 학원 안에서 유일 | 위와 같음 |
| `is_approved`, `is_lock` | `status` 하나 | 애매한 조합 제거 |
| 소셜 로그인 컬럼 | 삭제 | 소셜 로그인 보류 |
| `jwt_refresh_entity` 테이블 | Redis | TTL·회전 처리가 쉬움 |
| `lecture`(회차) → subject 직접 연결 | `course`(수업명) 추가, 회차는 course에 속함 | 수강·otp 단위 필요 |
| `classroom.total_seat` | `classroom_layout.seat_count` | 실제 좌석 수와 어긋남 방지 |
| 좌석이 교실에 직접 속함 | 배치 버전에 속함 | 템플릿 수정 시 예약 보호 |
| `reservation.seat_number`, `blocked_seat.seat_number` 복사 | 삭제, `seat` 조인 | 번호 변경 시 불일치 방지 |
| 강사를 회차에 연결 | 수업명에 연결 | 대강이 거의 없음 |

---

## 6. 확인 필요

1. ~~수업명 이름 중복~~ → 결정: 학원 안에서 막는다(삭제된 것 제외).
2. ~~동시 예약 처리~~ → 결정(잠정): 유니크 제약으로 판정, 락 없음. 예약 담당 팀원 의견 오면 재검토.
3. ~~반복 묶음 ID 타입~~ → 결정: 테이블 없이 `CHAR(36)` UUID v4(`UUID.randomUUID()`). 반복 설명 표시 요구가 생기면 `repeat_group` 테이블로 확장.
4. ~~예약 마감과 수업 시작~~ → 결정: `reservation_close_at <= starts_at`을 CHECK로 강제.
5. ~~명세 수정 후보~~ → **팀 합의 완료(2026-12-12, 슬랙)**. 노션 통합 기능명세서에 반영 중.
   - F02: 관리자 발급 = 초대 메일
   - F04·F05: 학년 입력 삭제, 이메일 입력·인증 추가
   - F08·F09: 아이디 찾기·비밀번호 재설정 = 이메일 인증번호 (같은 이메일 여러 학원이면 아이디 목록)
   - F17·F18: 이메일 표시·변경(재인증)
   - F26: 강제 탈퇴 시 예정 예약 자동 취소
   - F30·F31·F40·F44: 강사를 수업명에 연결
   - F45: 예약이 있으면 회차 삭제 불가, "이후 전체" 삭제는 예약 있는 회차 건너뜀
   - F25: 1차 제외
