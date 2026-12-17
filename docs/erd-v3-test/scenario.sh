#!/usr/bin/env bash
# ERD v3 시나리오 테스트 (MySQL 8.0, 컨테이너 seatops-erd-test).
# 사용: bash scenario.sh <ddl.sql>   — 매번 DB를 새로 만든다.
# 준비: docker run -d --name seatops-erd-test -e MYSQL_ROOT_PASSWORD=test -e MYSQL_DATABASE=seatops mysql:8.0
#       ddl.sql은 docs/erd-v3-ddl.md의 sql 블록: awk '/^```sql/{f=1;next} /^```/{f=0} f' docs/erd-v3-ddl.md > ddl.sql
set -u
C=seatops-erd-test
DDL=${1:?ddl.sql 경로}
q() { docker exec -i $C mysql -uroot -ptest seatops -N -e "$1" 2>&1 | grep -v "Using a password"; return "${PIPESTATUS[0]}"; }
PASS=0; FAIL=0
pass() { echo "PASS  $1"; PASS=$((PASS+1)); }
fail() { echo "FAIL  $1"; FAIL=$((FAIL+1)); }
ok()   { out=$(q "$2"); rc=$?; if [ $rc -ne 0 ] || echo "$out" | grep -q "^ERROR"; then fail "$1 :: $out"; else pass "$1"; fi; }
# err "설명" "SQL" 오류코드 [제약이름]
err()  { out=$(q "$2"); if echo "$out" | grep -q "ERROR $3" && { [ -z "${4:-}" ] || echo "$out" | grep -q "$4"; }; then pass "$1 (ERROR $3${4:+ $4})"; else fail "$1 :: expected ERROR $3 ${4:-}, got: ${out:-OK}"; fi; }
eq()   { out=$(q "$2"); [ "$out" = "$3" ] && pass "$1" || fail "$1 :: expected [$3] got [$out]"; }
# EXPLAIN의 key 컬럼(실제 선택 인덱스)만 본다
uses() { k=$(q "EXPLAIN $2" | awk -F'\t' '{print $7}'); [ "$k" = "$3" ] && pass "$1 (key=$k)" || fail "$1 :: key=$k"; }

docker exec $C mysql -uroot -ptest -e "DROP DATABASE IF EXISTS seatops; CREATE DATABASE seatops" 2>/dev/null
docker exec -i $C mysql -uroot -ptest seatops < "$DDL" 2>&1 | grep -v "Using a password" && { echo "DDL 실행 실패"; exit 1; }
eq "DDL: 테이블 19개" "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='seatops'" 19

N="NOW(6)"
TV="INSERT INTO template_version(id,academy_id,template_id,version_no,layout_json,content_hash,row_count,col_count,seat_count,created_at) VALUES"
CS="INSERT INTO course_session(id,academy_id,course_id,classroom_id,template_version_id,starts_at,ends_at,reservation_open_at,reservation_close_at,created_at,updated_at) VALUES"
RV="INSERT INTO reservation(academy_id,session_id,user_id,template_version_id,seat_id,reserved_at) VALUES"
BS="INSERT INTO blocked_seat(academy_id,session_id,template_version_id,seat_id) VALUES"
PRE="$N+INTERVAL 10 DAY,$N+INTERVAL 10 DAY+INTERVAL 2 HOUR,$N+INTERVAL 5 DAY,$N+INTERVAL 9 DAY,$N,$N"   # 오픈 전
OPEN="$N+INTERVAL 3 DAY,$N+INTERVAL 3 DAY+INTERVAL 2 HOUR,$N-INTERVAL 1 DAY,$N+INTERVAL 2 DAY,$N,$N"  # 오픈됨

# ---------- 계정·수업 ----------
ok "학원 2개" "INSERT INTO academy(id,name,created_at,updated_at) VALUES (1,'A',$N,$N),(2,'B',$N,$N)"
ok "슈퍼어드민(academy NULL)" "INSERT INTO users(id,academy_id,role,status,login_id,password_hash,name,email,created_at,updated_at) VALUES (1,NULL,'SUPER_ADMIN','ACTIVE','root','h','r','r@x',$N,$N)"
err "슈퍼어드민에 academy 지정 금지" "INSERT INTO users(academy_id,role,status,login_id,password_hash,name,email,created_at,updated_at) VALUES (1,'SUPER_ADMIN','ACTIVE','root2','h','r','r2@x',$N,$N)" 3819 ck_users_academy_role
ok "학생 users (학원1: 10,11,12 / 학원2: 20,21)" "INSERT INTO users(id,academy_id,role,status,login_id,password_hash,name,email,created_at,updated_at) VALUES (10,1,'STUDENT','ACTIVE','s10','h','s','s10@x',$N,$N),(11,1,'STUDENT','ACTIVE','s11','h','s','s11@x',$N,$N),(12,1,'STUDENT','ACTIVE','s12','h','s','s12@x',$N,$N),(20,2,'STUDENT','ACTIVE','s20','h','s','s20@x',$N,$N),(21,2,'STUDENT','ACTIVE','s21','h','s','s21@x',$N,$N)"
ok "student" "INSERT INTO student(user_id,academy_id,attendance_number,student_phone,parent_phone) VALUES (10,1,'0001','1','2'),(11,1,'0002','1','2'),(12,1,'0003','1','2'),(20,2,'0001','1','2')"
err "다른 학원으로 student 생성 금지" "INSERT INTO student(user_id,academy_id,attendance_number,student_phone,parent_phone) VALUES (21,1,'0009','1','2')" 1452 fk_student_user_tenant
ok "동의" "INSERT INTO user_consent(user_id,consent_type,policy_version,agreed,recorded_at) VALUES (10,'TERMS','v1',1,$N)"
ok "과목·강사·수업" "INSERT INTO subject(id,academy_id,name,created_at,updated_at) VALUES (1,1,'수학',$N,$N),(9,2,'영어',$N,$N); INSERT INTO instructor(id,academy_id,name,created_at,updated_at) VALUES (1,1,'김',$N,$N); INSERT INTO course(id,academy_id,subject_id,instructor_id,grade,name,join_code,created_at,updated_at) VALUES (1,1,1,1,'HIGH1','수학A','ABCD2345',$N,$N)"
err "같은 이름 과목 중복 금지" "INSERT INTO subject(academy_id,name,created_at,updated_at) VALUES (1,'수학',$N,$N)" 1062 uk_subject_name_active
ok "soft delete 후 같은 이름 재사용" "UPDATE subject SET deleted_at=$N WHERE id=1; INSERT INTO subject(id,academy_id,name,created_at,updated_at) VALUES (2,1,'수학',$N,$N)"
err "다른 학원 과목으로 수업 생성 금지" "INSERT INTO course(academy_id,subject_id,instructor_id,grade,name,created_at,updated_at) VALUES (1,9,1,'HIGH1','x',$N,$N)" 1452 fk_course_subject_tenant
ok "수강" "INSERT INTO enrollment(academy_id,user_id,course_id,created_at) VALUES (1,10,1,$N),(1,11,1,$N),(1,12,1,$N)"

# ---------- 교실·템플릿·버전 ----------
ok "교실 2개, 템플릿 각 1개" "INSERT INTO classroom(id,academy_id,name,created_at,updated_at) VALUES (1,1,'101',$N,$N),(2,1,'102',$N,$N); INSERT INTO seat_template(id,academy_id,classroom_id,name,created_at,updated_at) VALUES (1,1,1,'기본',$N,$N),(2,1,2,'기본',$N,$N)"
ok "교실 기본 템플릿 지정" "UPDATE classroom SET active_template_id=1 WHERE id=1"
err "다른 교실 템플릿을 기본으로 지정 금지" "UPDATE classroom SET active_template_id=2 WHERE id=1" 1452 fk_classroom_active_template
ok "v1 + 좌석 A1,A2,B1" "$TV (1,1,1,1,'{}',REPEAT('a',64),2,2,3,$N); INSERT INTO seat(id,academy_id,version_id,seat_number,row_idx,col_idx) VALUES (101,1,1,'A1',1,1),(102,1,1,'A2',1,2),(103,1,1,'B1',2,1)"
ok "학원2 템플릿·v9·좌석 901" "INSERT INTO classroom(id,academy_id,name,created_at,updated_at) VALUES (9,2,'201',$N,$N); INSERT INTO seat_template(id,academy_id,classroom_id,name,created_at,updated_at) VALUES (9,2,9,'기본',$N,$N); $TV (9,2,9,1,'{}',REPEAT('z',64),1,1,1,$N); INSERT INTO seat(id,academy_id,version_id,seat_number,row_idx,col_idx) VALUES (901,2,9,'A1',1,1)"
ok "회차 1·5 오픈 전, 2 오픈됨, 6 오픈됨(예약 0) — 모두 v1" "$CS (1,1,1,1,1,$PRE),(5,1,1,1,1,$PRE),(2,1,1,1,1,$OPEN),(6,1,1,1,1,$OPEN)"
err "회차 시간 역전 금지" "$CS (99,1,1,1,1,$N,$N-INTERVAL 1 HOUR,$N-INTERVAL 3 DAY,$N-INTERVAL 2 DAY,$N,$N)" 3819 ck_session_time

# ---------- 예약 ----------
ok "회차2 v1 A1 예약" "$RV (1,2,10,1,101,$N)"
err "같은 좌석 이중 예약 금지" "$RV (1,2,11,1,101,$N)" 1062 uk_reservation_session_seat
err "같은 학생 한 회차 2좌석 금지" "$RV (1,2,10,1,102,$N)" 1062 uk_reservation_session_user
ok "v2 생성: A1,A2,C1 (B1 없앰)" "$TV (2,1,1,2,'{}',REPEAT('b',64),3,2,3,$N); INSERT INTO seat(id,academy_id,version_id,seat_number,row_idx,col_idx) VALUES (201,1,2,'A1',1,1),(202,1,2,'A2',1,2),(203,1,2,'C1',3,1)"
err "예약: v1 회차에 v2 좌석 (버전 v1 표시)" "$RV (1,2,11,1,202,$N)" 1452 fk_reservation_seat_version
err "예약: v1 회차에 v2라고 속임" "$RV (1,2,11,2,202,$N)" 1452 fk_reservation_session_version
err "예약: 다른 학원 학생" "$RV (1,2,20,1,102,$N)" 1452 fk_reservation_student_tenant
err "예약: 다른 학원 좌석" "$RV (1,2,11,9,901,$N)" 1452 fk_reservation_session_version
err "예약 있는 회차2 버전 변경 금지" "UPDATE course_session SET template_version_id=2 WHERE id=2" 1451 fk_reservation_session_version

# ---------- 차단 ----------
ok "회차1에 A2·B1 차단(v1)" "$BS (1,1,1,102),(1,1,1,103)"
err "차단: v1 회차에 v2 좌석" "$BS (1,1,1,202)" 1452 fk_blocked_seat_version
err "차단: v1 회차에 v2라고 속임" "$BS (1,1,2,202)" 1452 fk_blocked_session_version
err "차단: 다른 학원 좌석" "$BS (1,1,9,901)" 1452 fk_blocked_session_version
err "차단 남은 채 회차1 버전 변경 금지" "UPDATE course_session SET template_version_id=2 WHERE id=1" 1451 fk_blocked_session_version
err "차단이 참조하는 좌석 삭제 금지" "DELETE FROM seat WHERE id=103" 1451 fk_blocked_seat_version
err "예약이 참조하는 좌석 삭제 금지" "DELETE FROM seat WHERE id=101" 1451 fk_reservation_seat_version

# ---------- 오픈 전 회차 이관 (문서 2절 절차 그대로) ----------
ok "회차5에 예약 1건 (예약 있는 오픈 전 회차)" "$RV (1,5,12,1,101,$N)"
ok "이관 절차 실행" "START TRANSACTION;
 CREATE TEMPORARY TABLE tgt (id BIGINT PRIMARY KEY);
 INSERT INTO tgt SELECT cs.id FROM course_session cs
   WHERE cs.academy_id=1 AND cs.template_version_id IN (SELECT id FROM template_version WHERE template_id=1)
     AND cs.reservation_open_at > NOW(6) ORDER BY cs.id FOR UPDATE;
 DELETE FROM tgt WHERE id IN (SELECT session_id FROM reservation WHERE academy_id=1 FOR SHARE);
 CREATE TEMPORARY TABLE blk (id BIGINT PRIMARY KEY, session_id BIGINT, seat_number VARCHAR(20));
 INSERT INTO blk SELECT b.id, b.session_id, s.seat_number FROM blocked_seat b JOIN seat s ON s.id=b.seat_id
   WHERE b.session_id IN (SELECT id FROM tgt) FOR UPDATE;
 DELETE FROM blocked_seat WHERE id IN (SELECT id FROM blk);
 UPDATE course_session SET template_version_id=2 WHERE id IN (SELECT id FROM tgt);
 INSERT INTO blocked_seat(academy_id,session_id,template_version_id,seat_id)
   SELECT 1, blk.session_id, 2, s.id FROM blk JOIN seat s ON s.version_id=2 AND s.seat_number=blk.seat_number;
 COMMIT;"
eq "회차1 → v2" "SELECT template_version_id FROM course_session WHERE id=1" 2
eq "회차5(예약 있음) → v1 유지" "SELECT template_version_id FROM course_session WHERE id=5" 1
eq "회차6(오픈됨, 예약 0) → v1 유지" "SELECT template_version_id FROM course_session WHERE id=6" 1
eq "회차1 차단: A2만 v2(202)로 이관, B1(v2에 없음)은 버림" "SELECT GROUP_CONCAT(CONCAT(template_version_id,':',seat_id)) FROM blocked_seat WHERE session_id=1" "2:202"
ok "회차1 v2 좌석 C1 예약" "$RV (1,1,11,2,203,$N)"
err "회차1(v2)에 v1 좌석 예약 금지" "$RV (1,1,10,1,101,$N)" 1452 fk_reservation_session_version

# ---------- 인덱스 (EXPLAIN key 컬럼) ----------
uses "오픈 전 회차 검색" "SELECT id FROM course_session WHERE academy_id=1 AND template_version_id=1 AND reservation_open_at > NOW()" idx_session_version_open
uses "학생 예약 조회" "SELECT session_id FROM reservation WHERE academy_id=1 AND user_id=10" idx_reservation_user
uses "수업별 회차 목록" "SELECT id FROM course_session WHERE academy_id=1 AND course_id=1 ORDER BY starts_at" idx_session_course_starts

# ---------- hard delete ----------
err "users 먼저 삭제 불가" "DELETE FROM users WHERE id=10" 1451
ok "탈퇴 순서: reservation → enrollment → user_consent → student → users" "START TRANSACTION;
 SELECT user_id FROM student WHERE academy_id=1 AND user_id=10 FOR UPDATE;
 DELETE FROM reservation WHERE academy_id=1 AND user_id=10;
 DELETE FROM enrollment WHERE academy_id=1 AND user_id=10;
 DELETE FROM user_consent WHERE user_id=10;
 DELETE FROM student WHERE user_id=10;
 DELETE FROM users WHERE id=10;
 COMMIT;"
ok "audit_log는 탈퇴한 사용자 id를 남김" "INSERT INTO audit_log(academy_id,actor_user_id,action,http_method,api_path,created_at) VALUES (1,10,'X','POST','/x',$N)"

echo "----"; echo "PASS=$PASS FAIL=$FAIL"; [ $FAIL -eq 0 ]
