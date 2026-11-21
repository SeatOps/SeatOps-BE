-- ------------------------------------------------------------
-- 06 시나리오 직후 DB 기준 정확성 검증 (k6가 본 결과와 별개로, 실제로 저장된 데이터를 확인)
--
-- - total_reservations   : LT 강의 예약 건수 -> 학생 수와 같아야 함
-- - contested_seat_count : 10명이 노린 LT-001의 예약 건수 -> 1
-- - max_per_seat         : 한 좌석에 잡힌 예약 최댓값 -> 1 (이중 예약 없음)
-- - max_per_user         : 한 학생이 잡은 예약 최댓값 -> 1 (1인 1좌석)
-- - seat_number_mismatch : reservation.seat_number와 실제 좌석 번호가 다른 건수 -> 0
--
-- 실행: .\k6\seed\run-sql.ps1 verify.sql
-- ------------------------------------------------------------

SELECT
    (SELECT COUNT(*)
     FROM reservation r
         JOIN lecture l ON r.lecture_id = l.id
         JOIN classroom c ON l.classroom_id = c.id
     WHERE c.name = 'LT-ROOM') AS total_reservations,

    (SELECT COUNT(*)
     FROM reservation r
         JOIN seat s ON r.seat_id = s.id
         JOIN classroom c ON s.classroom_id = c.id
     WHERE c.name = 'LT-ROOM' AND s.seat_number = 'LT-001') AS contested_seat_count,

    (SELECT IFNULL(MAX(cnt), 0) FROM (
        SELECT COUNT(*) AS cnt
        FROM reservation r
            JOIN seat s ON r.seat_id = s.id
            JOIN classroom c ON s.classroom_id = c.id
        WHERE c.name = 'LT-ROOM'
        GROUP BY r.lecture_id, r.seat_id) per_seat) AS max_per_seat,

    (SELECT IFNULL(MAX(cnt), 0) FROM (
        SELECT COUNT(*) AS cnt
        FROM reservation r
            JOIN `user` u ON r.user_id = u.id
        WHERE u.username LIKE 'lt\_user\_%'
        GROUP BY r.lecture_id, r.user_id) per_user) AS max_per_user,

    (SELECT COUNT(*)
     FROM reservation r
         JOIN seat s ON r.seat_id = s.id
         JOIN classroom c ON s.classroom_id = c.id
     WHERE c.name = 'LT-ROOM' AND r.seat_number <> s.seat_number) AS seat_number_mismatch;
