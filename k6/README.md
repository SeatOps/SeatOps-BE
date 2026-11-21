# k6 부하테스트

`k6-load-boilerplate` 스킬로 생성한 뒤, 사용자 피드백("예약이 열리는 시간에 로딩이 걸린다") 재현용
시나리오(05, 06)와 시드 데이터를 추가한 SeatOps 부하테스트입니다.

**주 시나리오는 `06-open-day-scenario.js`** 입니다. 실제 프론트(seatOps-FE-before)의 호출 순서를 그대로 따릅니다.
측정 결과는 [`REPORT.md`](REPORT.md)에 실행마다 한 줄씩 쌓입니다.

## 사전 준비

- [k6](https://k6.io/docs/get-started/installation/), MySQL Shell(`mysqlsh`)이 PATH에 있어야 합니다.
- 앱을 **local 프로필**로 띄웁니다 (Actuator `metrics`는 local에서만 노출): `.\gradlew bootRun`
- 테스트 데이터(LT 강의실 1개, 좌석 60석, 계정 `lt_user_001`~`lt_user_300` / 비밀번호 `Loadtest1234!`)를 넣습니다.
  **로컬 DB 전용**입니다. dev/prod DB에 실행하지 마세요.

```powershell
.\k6\seed\run-sql.ps1 seed.sql
New-Item -ItemType Directory -Force .\k6\results   # k6는 결과 폴더를 직접 만들지 않습니다
```

## 실행 방법 (프로젝트 루트에서)

```powershell
# 00~04는 강의가 "지금 열려 있는" 상태에서 실행
.\k6\seed\run-sql.ps1 reset-open.sql -OpenDelaySec 0
k6 run .\k6\scripts\00-smoke-check.js
k6 run .\k6\scripts\01-baseline.js
k6 run .\k6\scripts\02-mixed-traffic.js
k6 run .\k6\scripts\03-arrival-rate.js
k6 run .\k6\scripts\04-error-scenario.js

# 05: 리셋(60초 뒤 오픈) -> k6 -> InnoDB 락 지표 전/후 기록까지 한 번에
.\k6\run-open-rush.ps1 -RushVus 50
.\k6\run-open-rush.ps1 -RushVus 200 -ResultName open-rush-200vu-after-fix

# 06 (주 시나리오): 시드 재생성 -> 락 지표(전) -> k6 -> 락 지표(후) + DB 정합성 검증 -> REPORT.md 한 줄 추가
#   약 4.5분 걸림 (로그인 구간 3분 + 오픈 후 관측 1분). 좌석은 학생 수보다 많아야 함 (재시도용 빈 좌석)
.\k6\run-open-day.ps1 -Students 60 -Seats 120 -SqlLabel on
.\k6\run-open-day.ps1 -Students 200 -Seats 400 -SqlLabel off
# 빠른 동작 확인용 (로그인 구간 20초, REPORT.md에 안 남김)
.\k6\run-open-day.ps1 -Students 12 -Seats 24 -LoginWindowSec 20 -SqlLabel smoke -NoReport
```

SQL 출력 켬/끔은 스크립트가 아니라 **앱을 띄울 때** 정합니다 (`-SqlLabel`은 기록용 표시일 뿐):

```powershell
.\gradlew bootRun                                          # 켬 (local 기본값, prod와 같은 상태)
.\gradlew bootRun --args='--spring.jpa.show-sql=false'     # 끔
```

결과는 `k6/results/<이름>-summary.md`, `.json`(05·06은 `-lockstats-before/after.txt`, 06은 `-verify.txt`도)로 저장됩니다.
05·06의 리포트 하단에는 가설/판정 표가 붙습니다.

## 환경 변수

| 변수 | 기본값 | 설명 |
| --- | --- | --- |
| `BASE_URL` | `http://localhost:8080` | 테스트 대상 서버 주소 |
| `LECTURE_ID` | (자동) | 없으면 `/api/lectures/list`에서 `LT-ROOM` 강의를 찾음 |
| `LT_PASSWORD` | `Loadtest1234!` | 시드 계정 비밀번호 (seed.sql의 해시와 짝) |
| `HOT_SEAT_COUNT` / `HOT_SEAT_RATIO` | `10` / `0.7` | 앞 번호 N석을 인기 좌석으로 보고, 이 확률로 그 안에서 고름 |
| `MAX_RESERVE_RETRY` | `5` | "이미 예약된 좌석"일 때 다른 자리로 재시도하는 최대 횟수 |
| `POLL_INTERVAL_SECONDS` | `1` | (05) 오픈 전 새로고침 간격 |
| `MIN_SLEEP_SECONDS` / `MAX_SLEEP_SECONDS` | `1` / `3` | 요청 사이 sleep 범위(초) |
| `RESULT_NAME` | 시나리오명 | 결과 파일 이름 (덮어쓰기 방지용) |
| `TARGET_RATE` | `30` | (03) 초당 목표 요청 수 |
| `RUSH_VUS` | `50` | (05) 동시 학생 수 (시드 계정 수 300 이하) |
| `ARRIVAL_SPREAD_SECONDS` | `20` | (05) 오픈 전 학생들이 접속하는 시점 분산 |
| `MAX_WAIT_SECONDS` | `180` | (05) 오픈을 기다리는 최대 시간 |
| `MONITOR_DURATION` | `2m30s` | (05) HikariCP 지표 수집 시간. 오픈 지연 + 몰림 시간보다 길게 |
| `STUDENTS` / `SEATS` | `60` / `120` | (06) 학생 수 / 좌석 수. 실행 스크립트의 `-Students` / `-Seats` |
| `LOGIN_WINDOW_SECONDS` | `180` | (06) 오픈 몇 초 전부터 로그인이 퍼지는지 |
| `CONTESTED_COUNT` | `10` | (06) 같은 좌석(LT-001)을 노리는 학생 수 |
| `REFRESH_MIN_SECONDS` / `REFRESH_MAX_SECONDS` | `1` / `3` | (06) 오픈 전 홈 새로고침 간격 |
| `POST_OPEN_MONITOR_SECONDS` | `60` | (06) 오픈 후 HikariCP 지표를 더 수집하는 시간 |

## 시나리오 요약

| 파일 | 목적 | 실행 모델 |
| --- | --- | --- |
| `00-smoke-check.js` | 로그인·좌석조회·예약/취소·Actuator 노출 확인 | VU 1, iterations 3 |
| `01-baseline.js` | 좌석 현황 조회의 기준 성능 (전/후 비교 기준선) | ramping-vus, 최대 10 VU |
| `02-mixed-traffic.js` | 조회 80% + 예약→취소 20% | ramping-vus, 최대 50 VU |
| `03-arrival-rate.js` | 좌석 현황 조회 초당 요청 수 기준 부하 | constant-arrival-rate |
| `04-error-scenario.js` | 없는 좌석(400) / 이미 잡힌 좌석(400) / 토큰 없음(401) | constant-vus 5명, 1분 |
| `05-reservation-open-rush.js` | 오픈 전 새로고침 → 오픈 순간 일제히 예약 + HikariCP 1초 수집 (오픈 전 새로고침 API가 실제 프론트와 다름, 06 참고) | per-vu-iterations(학생 N명) + monitor 1 VU |
| `06-open-day-scenario.js` | 3분간 로그인 → 홈 새로고침(목록+내 예약) → 오픈 시각 동시 새로고침 → 좌석 조회 → 예약(10명은 같은 좌석) → 홈에서 내 좌석 확인 | per-vu-iterations(학생 N명) + monitor 1 VU |

## 가설과 보는 지표

| 가설 | 보는 지표 |
| --- | --- |
| ① HikariCP 커넥션 풀 고갈 | `hikari_pending_*` max, `hikari_active_*` max / 풀 크기, `hikari_acquire_max_ms_*`, 획득 타임아웃 건수 |
| ② 좌석 비관적 락 경합 | 예약 API p95, `lock-stats` 전/후 `Innodb_row_lock_waits`·`Innodb_row_lock_time` 차이 |
| ③ 오픈 전 새로고침 폭주 | (06) `http_req_duration{type:home-list,phase:preopen}`, 오픈 전 풀 대기 |
| ④ SQL 콘솔 출력 비용 | 같은 조건에서 `--spring.jpa.show-sql=false`로 앱을 띄워 결과 비교 |

06의 정확성 판정: 같은 좌석 10명 첫 시도 1명 성공 / 9명 실패, 배정 좌석 충돌 0, 내 좌석 확인 일치, 인프라 오류 0,
그리고 실행 후 `verify.sql`로 DB를 직접 확인(예약 건수 = 학생 수, LT-001 예약 1건, 이중 예약 없음).

## 주의

- **400이 전부 비즈니스 실패는 아닙니다.** `CustomControllerAdvice`가 `RuntimeException`을 모두 400으로 내려서,
  커넥션 풀 대기 타임아웃(30초)도 400으로 나옵니다. 그래서 예약 결과는 응답 메시지로 분류하고(`classifyReserveResponse`),
  알 수 없는 400은 `reserve_infra_error`로 셉니다. `http_req_failed`만 보면 장애를 놓칩니다.
- 05의 threshold는 **개선 목표**입니다. 개선 전 측정에서 threshold 미달(exit 99)은 정상일 수 있습니다.
- k6·앱·MySQL이 한 PC에서 돌기 때문에, VU를 크게 올리면 k6 자체가 CPU를 먹어 결과가 왜곡될 수 있습니다.
  로컬 PC는 dev EC2보다 성능이 좋아서 **같은 학생 수에서 병목이 덜 드러납니다.** 절대 수치보다 전/후 비교에 쓰세요.
- `.gitignore`는 실행 산출물인 `/k6/results/`만 제외합니다. 스크립트·시드·`REPORT.md`는 커밋 대상입니다.
- 06의 "획득 대기 최대 (오픈 전)"은 Micrometer 타이머 최댓값이 이전 실행에서 이어질 수 있어 실측이 아닐 수 있습니다.
- 06의 `open_fire_delay_ms`(오픈 시각 대비 발사 지연)가 회차마다 다르면 몰림 강도도 달라집니다. 비교할 때 같이 보세요.
