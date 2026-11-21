-- ------------------------------------------------------------
-- k6 부하테스트 전용 시드 데이터 — 로컬 DB(seatops_db) 전용. dev/prod DB에서 실행하지 마세요.
--
-- 설계 의도:
-- - 모든 데이터는 'LT'(Load Test) 접두사로 구분해서 기존 개발 데이터와 섞이지 않게 한다.
-- - 실행할 때마다 이전 LT 데이터를 지우고 다시 만들기 때문에 몇 번이든 재실행 가능하다.
-- - 테스트 계정은 API 회원가입(관리자 승인 필요)을 거치지 않도록 승인 완료 상태로 바로 넣는다.
--   비밀번호 해시는 Spring Security BCrypt(cost 10)로 'Loadtest1234!'를 해싱한 값이다.
--
-- 실행: .\k6\seed\run-sql.ps1 seed.sql [-SeatCount 60] [-UserCount 300] [-OpenDelaySec 0]
-- ------------------------------------------------------------

SET @SEAT_COUNT     = IFNULL(@SEAT_COUNT, 60);
SET @USER_COUNT     = IFNULL(@USER_COUNT, 300);
SET @OPEN_DELAY_SEC = IFNULL(@OPEN_DELAY_SEC, 0);

-- 1) 이전 LT 데이터 정리 (FK 역순)
DELETE r FROM reservation r
    JOIN lecture l ON r.lecture_id = l.id
    JOIN classroom c ON l.classroom_id = c.id
WHERE c.name = 'LT-ROOM';

DELETE r FROM reservation r
    JOIN `user` u ON r.user_id = u.id
WHERE u.username LIKE 'lt\_user\_%';

DELETE b FROM blocked_seat b
    JOIN lecture l ON b.lecture_id = l.id
    JOIN classroom c ON l.classroom_id = c.id
WHERE c.name = 'LT-ROOM';

DELETE l FROM lecture l
    JOIN classroom c ON l.classroom_id = c.id
WHERE c.name = 'LT-ROOM';

DELETE s FROM seat s
    JOIN classroom c ON s.classroom_id = c.id
WHERE c.name = 'LT-ROOM';

DELETE FROM classroom WHERE name = 'LT-ROOM';
DELETE FROM subject WHERE name = 'LT-Subject';
DELETE FROM instructor WHERE name = 'LT-Instructor';
DELETE FROM jwt_refresh_entity WHERE username LIKE 'lt\_user\_%';
DELETE FROM `user` WHERE username LIKE 'lt\_user\_%';

-- 2) 강의실 / 강사 / 과목
INSERT INTO classroom (name, totalSeat) VALUES ('LT-ROOM', @SEAT_COUNT);
SET @cid = LAST_INSERT_ID();

INSERT INTO instructor (name) VALUES ('LT-Instructor');
SET @iid = LAST_INSERT_ID();

INSERT INTO subject (name) VALUES ('LT-Subject');
SET @sid = LAST_INSERT_ID();

-- 3) 좌석: LT-001 ~ LT-<SEAT_COUNT>
--    앞 번호 좌석일수록 "인기 좌석"으로 쓰인다 (k6의 HOT_SEAT_COUNT 참고)
INSERT INTO seat (seat_number, classroom_id)
WITH RECURSIVE seq (n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < @SEAT_COUNT
)
SELECT CONCAT('LT-', LPAD(n, 3, '0')), @cid FROM seq;

-- 4) 강의: 예약 오픈 시각은 지금 + OPEN_DELAY_SEC
--    오픈 시각만 바꿔서 다시 돌릴 때는 reset-open.sql을 쓴다
INSERT INTO lecture (createdDate, startTime, endTime, reservationOpenAt, reservationCloseAt,
                     classroom_id, instructor_id, subject_id)
VALUES (NOW(6),
        NOW(6) + INTERVAL 1 DAY,
        NOW(6) + INTERVAL 1 DAY + INTERVAL 3 HOUR,
        NOW(6) + INTERVAL @OPEN_DELAY_SEC SECOND,
        NOW(6) + INTERVAL 1 DAY - INTERVAL 1 HOUR,
        @cid, @iid, @sid);

-- 5) 학생 계정: lt_user_001 ~ lt_user_<USER_COUNT> (승인 완료, 일반 로그인)
INSERT INTO `user` (username, password, nickname, role_type,
                    is_approved, is_lock, is_social, created_date, updated_date)
WITH RECURSIVE seq (n) AS (
    SELECT 1
    UNION ALL
    SELECT n + 1 FROM seq WHERE n < @USER_COUNT
)
SELECT CONCAT('lt_user_', LPAD(n, 3, '0')),
       '$2a$10$Ra.5bG61UmQdFSlVKVRA.Ojbf7qWFRWMrawWivXyGaHwoR3WIPyPu',
       CONCAT('lt-student-', LPAD(n, 3, '0')),
       'USER', TRUE, FALSE, FALSE, NOW(6), NOW(6)
FROM seq;

-- 6) 결과 확인
SELECT l.id                                                        AS lecture_id,
       l.reservationOpenAt                                         AS open_at,
       (SELECT COUNT(*) FROM seat WHERE classroom_id = @cid)       AS seats,
       (SELECT COUNT(*) FROM `user` WHERE username LIKE 'lt\_user\_%') AS users
FROM lecture l
WHERE l.classroom_id = @cid;
