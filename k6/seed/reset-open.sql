-- ------------------------------------------------------------
-- 같은 시드 데이터로 "예약 오픈 순간"을 반복 재현하기 위한 리셋 스크립트
--
-- 하는 일:
-- - LT 강의의 예약을 전부 비운다 (좌석이 다시 전부 AVAILABLE)
-- - 예약 오픈 시각을 지금 + OPEN_DELAY_SEC로 다시 맞춘다
-- - 지난 실행에서 쌓인 LT 계정의 refresh 토큰을 지운다
--
-- 실행: .\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 60
-- ------------------------------------------------------------

SET @OPEN_DELAY_SEC = IFNULL(@OPEN_DELAY_SEC, 60);

DELETE r FROM reservation r
    JOIN lecture l ON r.lecture_id = l.id
    JOIN classroom c ON l.classroom_id = c.id
WHERE c.name = 'LT-ROOM';

DELETE r FROM reservation r
    JOIN `user` u ON r.user_id = u.id
WHERE u.username LIKE 'lt\_user\_%';

UPDATE lecture l
    JOIN classroom c ON l.classroom_id = c.id
SET l.reservationOpenAt = NOW(6) + INTERVAL @OPEN_DELAY_SEC SECOND
WHERE c.name = 'LT-ROOM';

DELETE FROM jwt_refresh_entity WHERE username LIKE 'lt\_user\_%';

SELECT l.id AS lecture_id, l.reservationOpenAt AS open_at, NOW(6) AS now_at
FROM lecture l
    JOIN classroom c ON l.classroom_id = c.id
WHERE c.name = 'LT-ROOM';
