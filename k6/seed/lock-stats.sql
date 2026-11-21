-- ------------------------------------------------------------
-- 가설② (좌석 비관적 락 대기) 확인용 InnoDB 지표
--
-- 이 값들은 MySQL 서버 기동 후 누적값이라, 테스트 직전/직후에 한 번씩 실행해서 차이(delta)를 본다.
-- - Innodb_row_lock_waits : 행 락을 기다려야 했던 횟수
-- - Innodb_row_lock_time  : 행 락 대기에 쓴 총 시간(ms)
-- - Innodb_row_lock_time_max : 가장 오래 기다린 1건(ms) — 서버 기동 후 최댓값이라 직전 값보다 커졌을 때만 의미 있음
-- - Threads_connected / Max_used_connections : 앱이 실제로 DB 커넥션을 몇 개까지 썼는지
--
-- 앱 코드에 타이밍 로그를 심는 대신 DB 지표를 쓰는 이유:
-- 측정 대상 코드(예약 트랜잭션)를 건드리지 않아야 "측정 때문에 느려진 것"과 "원래 느린 것"이 섞이지 않는다.
--
-- 실행: .\k6\seed\run-sql.ps1 lock-stats.sql
-- ------------------------------------------------------------

SHOW GLOBAL STATUS
WHERE Variable_name IN (
    'Innodb_row_lock_waits',
    'Innodb_row_lock_time',
    'Innodb_row_lock_time_avg',
    'Innodb_row_lock_time_max',
    'Innodb_row_lock_current_waits',
    'Threads_connected',
    'Max_used_connections'
);
