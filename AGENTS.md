# SeatOps 백엔드 AI 작업 규칙

원본: 볼트 06 AI 도구/AI 공통 규칙 (볼트 경로는 환경변수 SEATOPS_VAULT 로 찾는다. 경로를 직접 적지 않는다.)
저장소 안에서 규칙 내용은 이 파일 하나에만 쓴다. CLAUDE.md 같은 도구별 파일은 이 파일을 가리키기만 한다.
공통 규칙을 바꿀 때는 볼트 → 백엔드 AGENTS.md → 프론트 AGENTS.md 순서로 함께 고친다.

## 공통 규칙 (볼트 원본 복사본)

### 1. 옵시디언 확인
- 작업 전에 해당 기능의 기능명세(02 설계/기능명세서)와 API 명세(02 설계/API 명세서)만 읽는다. 볼트 전체를 읽지 않는다.
- 클래스·변수·API 필드·화면 문구는 용어집(유비쿼터스 언어)의 표준어와 코드 이름을 따른다.
- 용어집에 없는 새 용어가 필요하면 임의로 만들지 않고 제안만 한다.

### 2. 피그마 확인
- 백엔드는 API 응답 필드가 명세만으로 애매할 때만 조회한다. 파일 전체를 조회하지 않고 필요한 노드만 본다.
- 피그마는 Figma MCP로 팀 프로젝트 피그마 파일을 조회한다. 기능명세의 기능 코드(예: ADM-001)와 피그마 페이지 매칭은 준비 중이며, 매칭이 생기면 기능 코드로 해당 페이지만 찾는다.

### 3. 서로 다르면 멈추고 묻기
- 볼트·피그마·코드 내용이 서로 다르면 어느 한쪽에 맞추지 말고 멈추고 사람에게 묻는다.

### 4. 볼트 문서 수정
- AI는 볼트 문서를 직접 고치지 않고 수정안만 제안한다.
- 팀이 검토한 뒤 고쳐 달라고 요청하면 그때 고친다. 고칠 때는 문서 맨 아래 변경 기록에 한 줄 추가하고 작성자는 "요청자 (AI)"로 적는다.

## 구조

- 목표 구조는 헥사고날이다. 호출 흐름: Controller → Request/Command → UseCase → Service → Domain → Port/Adapter → Repository/JPA
- 패키지 이름은 usecase / repository 스타일을 쓴다. port/in, port/out 은 쓰지 않는다.
- 새 도메인은 헥사고날로 만든다. 레거시 MVC 코드는 착콩ERD 전환 때 모두 지웠다. 공통 코드는 global/{error,logging,security,audit,config}에 둔다.
- 새 도메인의 컨트롤러·포트·예외·로그·이벤트는 docs/tenant-guide.md 를 따른다(학원 격리, @CurrentUser, @PreAuthorize, @Audited, ErrorCode). 권한·감사·academyId 누락은 ArchitectureTest 가 잡는다.
- 헥사고날 전환은 refactor/{domain}/... 브랜치에서 계획 승인을 받은 뒤에만 한다.
- 레거시 vs 착콩ERD: ADMIN/USER/GUEST 역할과 네이버 OAuth2는 레거시라 지웠다. 되살리지 않는다. 모든 코드는 착콩ERD(SUPER_ADMIN/ACADEMY_ADMIN/STUDENT, 자체 로그인, academy_id 멀티테넌트)를 따른다.
- 객체 변환은 MapStruct를 쓴다. 의존성 추가는 아래 승인 영역이다.
- 기능을 개발하거나 API 계약·동작을 바꾸면, 완료 보고 전에 해당 기능명세·API 명세 노트의 수정안을 함께 낸다(백엔드 규칙, 공통 규칙 4번에 따라 사람이 승인하면 고친다). 계약의 기준은 볼트 명세다. 바뀐 게 없으면 "볼트 수정 없음"이라고 적는다.
- API 문서는 springdoc(Swagger)으로 만들고, 계약의 기준은 볼트 API 명세다. 애노테이션은 최소한만 단다: 컨트롤러에 `@Tag`, 메서드에 `@Operation(summary = "... (기능 코드)")`, `@ApiResponse`는 그 API의 업무 오류(404·409 등, description은 ErrorCode 이름)와 200이 아닌 성공(201·204)에만 단다. 오류를 적는 메서드는 성공 응답(200 포함)도 함께 적는다(빠뜨리면 문서에서 성공 응답이 사라진다). 오류 응답 모양은 `OpenApiConfig`가 `GlobalApiErrorResponse`로 채운다. 경로·필드·필수·글자 수처럼 코드에서 자동으로 읽히는 것과 공통 400·401·403, 오류 문구는 적지 않는다. 운영(prod)에서는 끈다. 자세한 규칙은 볼트 04 개발/백엔드/Swagger API 문서 설정.
- 테이블은 Flyway로 관리한다(변경은 새 V 파일). 각자 맡은 바운디드 컨텍스트의 마이그레이션과 JPA Entity를 만든다. 새 V 번호는 develop 에 머지하기 직전에 다음 번호를 잡고 슬랙에 공유하며, 겹치면 늦게 머지하는 쪽이 올린다. 블루그린 배포 중 옛 앱이 쓰는 컬럼은 지우거나 이름을 바꾸지 않는다. 예외: 출시 전 V3 의 PK 이름 변경만 허용한다(배포 중 옛 앱 오류와 롤백 불가를 감수한다).
- Entity 참조: 같은 어그리게이트 안은 @ManyToOne·@OneToOne(LAZY)으로 연결한다. 다른 어그리게이트는 같은 컨텍스트여도 `Long xxxId`만 두고 DB 외래 키는 유지한다. 다른 컨텍스트의 기능·데이터는 필요한 쪽이 포트를 만들고 어댑터가 상대 UseCase를 호출한다(상대의 Repository·Entity 직접 사용 금지). 화면용 목록 조회 쿼리만 조인을 허용한다.

## 차단과 승인

| 등급 | 대상 | 수단 |
|---|---|---|
| 차단 | AI의 main·develop 커밋·푸시, 모든 force·삭제 푸시(`--force`, `-f`, `--force-with-lease`, `--all`, `--mirror`, `--delete`) | 이 규칙 + 훅(Claude·Antigravity·Codex) |
| 차단 | .env* 파일 수정 (비밀값 없는 .env.example 은 허용) | 훅(Claude·Antigravity·Codex) |
| 차단 | 이미 git에 있는 **/db/migration/**/V*.sql 수정 (새 V 파일 추가는 허용) | 훅(Claude·Antigravity·Codex) + CI |
| 승인 후 진행 | 작업 브랜치 `git commit`·`git push`, GitHub 이슈·PR 생성(`gh issue/pr create`), build.gradle 의존성, Security·JWT·필터, API 계약(URL·요청/응답 필드), 새 Flyway 마이그레이션 | 이 규칙 |

- AI는 **사용자의 명시적 승인 없이** 커밋·푸시·GitHub 이슈/PR 생성을 실행하지 않는다. 승인을 받으면 작업 브랜치(`feature|fix|refactor|docs|test|chore/...`)에서만 커밋·푸시한다. `main`·`develop` 직접 커밋·푸시와 force/삭제 푸시는 훅이 강제 차단한다.
- PR 머지는 사람이 직접 한다. AI는 머지하지 않는다.
- 훅이 없거나 꺼진 도구도 위 표를 똑같이 지킨다. 마지막 방어선은 CI다.
- git pre-commit 훅은 사람과 AI를 구분하지 못해 쓰지 않는다.
- 훅이 막으면 우회하지 말고 이유를 사람에게 알린다.
- 훅 설정은 .claude/settings.json, .agents/hooks.json, .codex/hooks.json 에 있고, 판정은 셋이 함께 쓰는 .agents/hooks/guard.mjs (Node 18 이상, Windows·macOS 공용)가 한다.
- 훅이 입력을 못 읽으면 막는다. Claude는 훅 실행 실패(node 없음 등)도 막는다.
- Codex는 훅을 처음 받거나 바뀐 뒤 /hooks 에서 검토·신뢰해야 동작한다.
- 훅 수정 후 확인: node --test .agents/hooks/guard.test.mjs (CI에서도 돈다)

## 계획 승인

- 새 기능, 파일 3개 이상 변경, 위 승인 영역 → 계획(바꿀 파일·계층·테스트)을 먼저 보여 주고 승인을 기다린다.
- 파일 1~2개 수정 → 무엇을 고칠지 한 줄 말하고 바로 수정한다. 사람은 커밋 전 diff로 확인한다.

## 완료 기준

- 테스트가 통과해야 "완료"다. 명령: ./gradlew test (Windows PowerShell: .\gradlew.bat test)
- 테스트는 Testcontainers로 MySQL·Redis를 띄우므로 Docker가 켜져 있어야 한다. Docker 미기동 등으로 못 돌리면 "미실행"으로 보고한다. 통과로 치지 않는다.
- 실패하면 최대 3회까지 고쳐 다시 돌린다. 그래도 실패하면 멈추고 원인을 보고한다.

## 답변·커밋 형식

- 답변은 한국어로, 결론 한 문장 → 쉬운 말 설명 → 간결하게(군더더기 없이) 쓴다.
- 커밋·PR 제목은 `type: 명사형 요약`으로 쓴다(괄호 scope와 "~한다" 문장형 어미는 쓰지 않고, 여러 항목은 "및", "&"로 잇는다). 본문은 쉬운 말 2~3줄, AI 표기(`Co-Authored-By` 등)는 넣지 않는다.
- type 은 feat / fix / refactor / docs / test / chore 중 하나다.

## 브랜치 (경량 Git Flow)

- main 은 배포, develop 은 개발 기본 브랜치다.
- 작업 브랜치: feature|fix|refactor|docs|test|chore/{domain}/{영어-kebab-설명}. develop 에서 만들어 develop 으로 PR 한다.
- hotfix/{설명}: main 에서 만들어 main 과 develop 으로 PR 한다.
- release/* 브랜치는 배포 안정화 기간이 필요해지면 추가한다.
- develop·main 에 직접 푸시하지 않는다. PR + 리뷰 1명 + CI 통과가 필요하다.
- 리뷰어가 2시간 무응답이면 사유를 PR에 적고 셀프 머지할 수 있다.

## 테스트

| 층 | 언제 |
|---|---|
| 서비스 단위 테스트 | 기능마다 1개 이상 필수. 포트는 mock, Spring 없이. 시간 규칙은 고정 Clock 사용 |
| @WebMvcTest | API 계약을 새로 만들거나 바꿀 때만 |
| 리포지토리 테스트(Testcontainers MySQL 8.0) | 직접 쓴 쿼리·락이 있을 때만. H2로 대신하지 않는다 |
| 통합 테스트 @SpringBootTest | 핵심 시나리오만, 팀 상한 10개. `support/IntegrationTestSupport`를 상속해 컨테이너와 컨텍스트를 공유하고 느려지면 @Tag("slow") 로 분리 |

핵심 통합 시나리오:
1. 같은 좌석 동시 예약·변경 → 1명만 성공, 실패자는 기존 좌석 유지
2. 같은 회차 중복 예약 거부
3. 예약이 있거나 진행 중·종료된 회차 삭제 거부, "이후 전체" 삭제 시 해당 회차 건너뜀
4. 끝나지 않은 수업(예약 오픈 전·후 모두)이 쓰는 좌석 템플릿 삭제 거부
5. 학생 본인·관리자 강제 탈퇴 시 끝나지 않은 수업의 예약 자동 취소 후 탈퇴
6. 권한: STUDENT 는 관리자 API 403, ACADEMY_ADMIN 은 SUPER_ADMIN 전용 API 거부, 다른 학생 예약 취소 거부
7. 로그아웃·변조 토큰 재발급 거부
8. 좌석 템플릿 수정 → 새 버전 생성, 오픈 전 회차만 이동(예약 있는 회차 제외), 동시 수정 시 낙관적 락
9. 학원 간 격리: 다른 학원의 관리자·학생이 접근하면 거부

위 목록 밖의 규칙은 통합 테스트로 늘리지 말고 서비스 단위 테스트로 쓴다. 예: 승인 전 계정 로그인 거부, 재발급 후 옛 수업 코드 거부, 예약 오픈 전·마감·시작 후 취소·변경 기간 밖.

## CI

- GitHub Actions가 develop·main 대상 PR에서 돈다. 러너의 Docker에서 Testcontainers(MySQL 8.0·Redis)로 ./gradlew build 를 실행한다.
- 이미 있는 마이그레이션 V*.sql 이 수정·삭제되면 CI가 실패한다. 새 V 파일 추가는 통과한다.
- 로컬에서 ./gradlew test 가 통과해도 CI 통과 전에는 머지하지 않는다.

## 팀 스킬

- new-domain: 헥사고날 도메인 뼈대를 만든다.
- plan-feature: 볼트 명세를 읽고 변경 계획을 세워 승인을 기다린다.
- 원본은 .agents/skills/{이름}/SKILL.md 다.

## 자주 하는 실수

AI가 실수하면 날짜와 한 줄을 여기에 추가한다. 같은 실수가 반복되면 훅이나 CI 검사로 승격한다.

- 2026-12-17 · hide mission record의 --evidence에 여러 줄을 넘겨 첫 줄만 기록됨 → 한 줄 문자열로 ' / '로 이어 쓴다
- 2026-12-17 · 윈도우에서 파일 여러 개를 셸 명령 하나로 만들다 길이 제한에 걸려 통째로 실행되지 않음 → 파일 쓰기 도구를 쓰거나 명령을 나누고, 실행 결과를 확인한 뒤 완료로 표시한다
- 2026-12-17 · 학원 전환 토큰에 역할을 더하기만 해 슈퍼어드민 전용 API까지 열림 → 권한을 바꾸면 되는 API와 함께 막혀야 하는 API의 403도 테스트한다
- 2026-12-17 · hide letter의 --body도 윈도우에서 첫 줄만 전달됨(record만의 문제가 아님) → 모든 hide 명령의 글은 ' / '로 이은 한 줄로 보내고, 응답의 body로 전체가 갔는지 확인한다
- 2026-12-17 · 문서끼리 다른 규칙(PENDING 로그인)을 한쪽 문서만 보고 브리프에 확정해 적음 → 브리프 쓰기 전 볼트 API 명세·기능명세·저장소 문서를 대조하고 다르면 먼저 묻는다
- 2026-12-18 · GitHub 이슈 없이 커밋·푸시함(반복) → 커밋·푸시를 요청받으면 이슈도 같이 만들고 커밋 본문에 번호를 적는다. 이 작업의 열린 이슈가 이미 있으면 그 번호를 쓴다

