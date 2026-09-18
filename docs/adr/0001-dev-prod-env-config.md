# ADR-0001: dev/prod 환경설정을 지금 .env 구조로 전환할지 여부

- 프로젝트: SeatOps-BE (deachan v2)
- 날짜: 2026-09-18
- 상태: 결정됨

## 배경 (Context)

v1(`vincent-an/deachan-project`)은 실제 학원에서 운영 중인 서비스로, 1일 동시접속 약 60명.
v2(`SeatOps/SeatOps-BE`)는 다음 이유로 새 리포에서 시작:
- v1은 단순 MVC 패턴 → v2는 헥사고날 아키텍처로 전환
- 사용자 설문에서 "느리다"는 응답이 많아 병목구간 측정·개선 필요
- 추가 기능 도입 가능성

`application-dev.yml`, `application-prod.yml`에 v1의 실제 RDS(`sidaewon-db`) 계정/비밀번호가 평문으로 남아있어, git에 커밋하려 할 때 자격증명 유출 방지 장치에 막힘. 이걸 계기로 "지금 당장 배포할 것도 아닌데 dev/prod 설정을 미리 정리해둘 가치가 있는가"를 검토.

## 확인된 사실 (질의응답)

| 질문 | 답 |
|---|---|
| v1과 v2의 관계 | **완전 대체(컷오버)**. v1은 2026년 11월(수능) 전까지 유지, 2027년 2월 개강 전까지 v2로 완전 전환 |
| DB 인프라 | v1의 `sidaewon-db` RDS를 재사용하지 않고 **새 RDS 인프라를 새로 구성** |
| 스키마 변경 여부 | 당분간 **스키마 구조는 유지**. 배포 직전 v1 운영 DB의 최신 덤프를 export → 신규 RDS에 import. 이후 테이블 추가는 신규 Flyway 마이그레이션으로 관리 |
| 첫 배포 시점 | **3주~1.5개월 내**, 대상은 **dev**(내부 검증). 안정화되면 prod로 빠르게 전환 가능성 있음 |

## 결정 (Decision)

`application-dev.yml` / `application-prod.yml`을 **지금** `local`/`docker` 프로필과 동일한 방식으로 전환한다:
- datasource url/username/password, naver redirect-uri를 전부 `${DEV_DB_URL}`, `${DEV_DB_USERNAME}`, `${DEV_DB_PASSWORD}`, `${DEV_NAVER_REDIRECT_URI}` (prod는 `PROD_*`) 플레이스홀더로 교체
- `.env` / `.env.example`에 해당 키를 빈 값으로 추가 — 실제 값은 신규 RDS 인프라 프로비저닝이 끝나는 대로 채움
- v1의 기존 실제 값(`sidaewon-db` 호스트, `sidaewon`/`tleodnjs12!` 등)은 **폐기** — 새 인프라를 파는 순간 어차피 재사용되지 않는 값이라 이관하지 않음

파일을 통째로 빼서 나중에 다시 만드는 대안은 채택하지 않음: 구조(플레이스홀더 매핑, flyway locations, hikari pool 크기 등)는 이미 확정 가능한 정보이고, 지금 만들어둬도 비용이 거의 없으며, 3~6주 뒤 실제로 필요해질 것이 확실하기 때문.

## 결과 (Consequences)

- v1의 만료된 실제 자격증명이 v2 git 히스토리에 전혀 들어가지 않음
- 신규 RDS 프로비저닝 완료 시, 코드 변경 없이 `.env`의 빈 값만 채우면 dev 배포 가능
- naver OAuth redirect-uri도 신규 도메인이 정해질 때까지 미확정 상태로 열어둠 (v1의 `dev-api.sidaewon.com`을 그대로 두면 오히려 오해를 유발하므로 placeholder로 비워둠)
