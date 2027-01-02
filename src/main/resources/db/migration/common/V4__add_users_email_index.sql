-- 아이디 찾기·인증번호 발송의 이메일 조회가 전체 스캔이 되지 않게 한다
-- 기존 복합 유니크(academy_id, email)는 학원을 모르는 조회에 쓰이지 않는다
CREATE INDEX idx_users_email ON users (email);
