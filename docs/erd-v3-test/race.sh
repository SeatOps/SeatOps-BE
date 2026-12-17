#!/usr/bin/env bash
# ERD v3 동시성 테스트 (MySQL 8.0 기본 격리 수준 REPEATABLE READ).
# 사용: bash race.sh <ddl.sql>   — 매번 DB를 새로 만든다.
# 준비: docker run -d --name seatops-erd-test -e MYSQL_ROOT_PASSWORD=test -e MYSQL_DATABASE=seatops mysql:8.0
#       ddl.sql은 docs/erd-v3-ddl.md의 sql 블록: awk '/^```sql/{f=1;next} /^```/{f=0} f' docs/erd-v3-ddl.md > ddl.sql
set -u
C=seatops-erd-test
DDL=${1:?ddl.sql 경로}
TMP=$(mktemp -d)
q() { docker exec -i $C mysql -uroot -ptest seatops -N -e "$1" 2>&1 | grep -v "Using a password"; }
PASS=0; FAIL=0
check() { if [ "$2" = "$3" ]; then echo "PASS  $1"; PASS=$((PASS+1)); else echo "FAIL  $1 :: expected [$3] got [$2]"; FAIL=$((FAIL+1)); fi; }
has()   { if echo "$2" | grep -q "$3"; then echo "PASS  $1 ($3)"; PASS=$((PASS+1)); else echo "FAIL  $1 :: expected $3, got: ${2:-OK}"; FAIL=$((FAIL+1)); fi; }
# 백그라운드 트랜잭션: 잠금을 잡고 3초 뒤 커밋. 결과는 파일로.
bg() { ( q "START TRANSACTION; $2; SELECT SLEEP(3); COMMIT;" > "$TMP/$1" ) & }

docker exec $C mysql -uroot -ptest -e "DROP DATABASE IF EXISTS seatops; CREATE DATABASE seatops" 2>/dev/null
docker exec -i $C mysql -uroot -ptest seatops < "$DDL" 2>&1 | grep -v "Using a password" && { echo "DDL 실행 실패"; exit 1; }
N="NOW(6)"; PRE="$N+INTERVAL 10 DAY,$N+INTERVAL 10 DAY+INTERVAL 1 HOUR,$N+INTERVAL 1 DAY,$N+INTERVAL 9 DAY,$N,$N"
q "INSERT INTO academy(id,name,created_at,updated_at) VALUES (1,'A',$N,$N);
 INSERT INTO users(id,academy_id,role,status,login_id,password_hash,name,email,created_at,updated_at) VALUES (11,1,'STUDENT','ACTIVE','s11','h','s','s11@x',$N,$N);
 INSERT INTO student(user_id,academy_id,attendance_number,student_phone,parent_phone) VALUES (11,1,'0002','1','2');
 INSERT INTO subject(id,academy_id,name,created_at,updated_at) VALUES (1,1,'수학',$N,$N);
 INSERT INTO instructor(id,academy_id,name,created_at,updated_at) VALUES (1,1,'김',$N,$N);
 INSERT INTO course(id,academy_id,subject_id,instructor_id,grade,name,created_at,updated_at) VALUES (1,1,1,1,'HIGH1','수학A',$N,$N);
 INSERT INTO classroom(id,academy_id,name,created_at,updated_at) VALUES (1,1,'101',$N,$N);
 INSERT INTO seat_template(id,academy_id,classroom_id,name,created_at,updated_at) VALUES (1,1,1,'기본',$N,$N);
 INSERT INTO template_version(id,academy_id,template_id,version_no,layout_json,content_hash,row_count,col_count,seat_count,created_at) VALUES (1,1,1,1,'{}',REPEAT('a',64),1,2,2,$N),(2,1,1,2,'{}',REPEAT('b',64),1,2,2,$N);
 INSERT INTO seat(id,academy_id,version_id,seat_number,row_idx,col_idx) VALUES (101,1,1,'A1',1,1),(102,1,1,'A2',1,2),(201,1,2,'A1',1,1),(202,1,2,'A2',1,2);
 INSERT INTO course_session(id,academy_id,course_id,classroom_id,template_version_id,starts_at,ends_at,reservation_open_at,reservation_close_at,created_at,updated_at) VALUES (3,1,1,1,1,$PRE),(4,1,1,1,1,$PRE),(7,1,1,1,1,$PRE),(8,1,1,1,1,$PRE);" >/dev/null

echo "[1] 예약이 먼저 잠금(미커밋) → 버전 변경"
bg r1 "INSERT INTO reservation(academy_id,session_id,user_id,template_version_id,seat_id,reserved_at) VALUES (1,3,11,1,102,$N)"
sleep 1; r=$(q "UPDATE course_session SET template_version_id=2 WHERE id=3"); wait
has   "  버전 변경은 실패" "$r" "ERROR 1451"
check "  회차3은 v1 유지, 예약 1건" "$(q 'SELECT CONCAT(template_version_id,"/",(SELECT COUNT(*) FROM reservation WHERE session_id=3)) FROM course_session WHERE id=3')" "1/1"

echo "[2] 버전 변경이 먼저 잠금(미커밋) → 옛 버전 좌석 예약"
bg r2 "UPDATE course_session SET template_version_id=2 WHERE id=4"
sleep 1; r=$(q "INSERT INTO reservation(academy_id,session_id,user_id,template_version_id,seat_id,reserved_at) VALUES (1,4,11,1,102,$N)"); wait
has   "  옛 버전 예약은 실패" "$r" "ERROR 1452"
check "  회차4는 v2, 예약 0건" "$(q 'SELECT CONCAT(template_version_id,"/",(SELECT COUNT(*) FROM reservation WHERE session_id=4)) FROM course_session WHERE id=4')" "2/0"

# [3] 관리자 A가 차단을 넣는 중(미커밋)에 관리자 B가 템플릿 저장(이관)을 시작.
#     B는 먼저 일반 SELECT로 스냅샷을 만든 뒤 회차 잠금에서 A를 기다린다.
migrate() { # $1 = 회차 id, $2 = 차단 읽기 방식(FOR UPDATE 또는 빈 값)
  q "START TRANSACTION;
   SELECT COUNT(*) FROM seat_template;
   SELECT id FROM course_session WHERE id=$1 FOR UPDATE;
   -- 애플리케이션이 차단 목록을 읽어 오는 것과 같다(INSERT...SELECT는 항상 잠금 읽기라 쓰지 않음)
   SELECT GROUP_CONCAT(s.seat_number) INTO @nums FROM blocked_seat b JOIN seat s ON s.id=b.seat_id WHERE b.session_id=$1 $2;
   DELETE FROM blocked_seat WHERE session_id=$1;
   UPDATE course_session SET template_version_id=2 WHERE id=$1;
   INSERT INTO blocked_seat(academy_id,session_id,template_version_id,seat_id) SELECT 1,$1,2,s.id FROM seat s WHERE s.version_id=2 AND FIND_IN_SET(s.seat_number, @nums);
   COMMIT;"
}
echo "[3a] 차단을 FOR UPDATE로 읽는 이관 (문서 규칙)"
bg r3 "INSERT INTO blocked_seat(academy_id,session_id,template_version_id,seat_id) VALUES (1,7,1,102)"
sleep 1; r=$(migrate 7 "FOR UPDATE"); wait
check "  이관 성공" "$(echo "$r" | grep -c ERROR)" "0"
check "  A의 차단이 v2 A2(202)로 살아 있음" "$(q 'SELECT GROUP_CONCAT(CONCAT(template_version_id,":",seat_id)) FROM blocked_seat WHERE session_id=7')" "2:202"

echo "[3b] 대조군: 차단을 일반 SELECT로 읽는 이관 (규칙 위반 시 무슨 일이 생기나)"
bg r4 "INSERT INTO blocked_seat(academy_id,session_id,template_version_id,seat_id) VALUES (1,8,1,102)"
sleep 1; r=$(migrate 8 ""); wait
lost=$(q 'SELECT COUNT(*) FROM blocked_seat WHERE session_id=8')
check "  대조군: A의 차단이 사라짐 (REPEATABLE READ 스냅샷 문제 재현)" "$lost" "0"

rm -rf "$TMP"
echo "----"; echo "PASS=$PASS FAIL=$FAIL"; [ $FAIL -eq 0 ]
