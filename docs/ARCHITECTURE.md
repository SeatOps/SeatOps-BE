# SeatOps-BE 아키텍처 스냅샷 (리팩토링 전)

> 이 문서는 **헥사고날 아키텍처 리팩토링 착수 전**, v2 초기 시점의 현재 구조를 기록한 스냅샷입니다.
> [graphify](https://github.com/graphify-labs/graphify)로 코드베이스를 분석해서 정리했습니다.
> 인터랙티브로 직접 탐색하고 싶으면 `graphify-out/graph.html`을 브라우저로 열어보세요(설치 없이 바로 열림).
> 2026-12 ERD v3 전환으로 아래의 레거시 코드(`classroom`·`user`·`jwt`·`filter`·`handler`·`util`, 네이버 OAuth2)는 지워졌습니다. 현재 구조가 아니라 과거 기록으로 읽어 주세요.

## 한눈에 보기
- Spring Boot 4.0 / Java 21, MySQL(Flyway), Spring Security + JWT + 네이버 OAuth2
- 639개 노드 · 1813개 관계 · 39개 모듈 군집(community)으로 분석됨
- 현재 구조: **단순 계층형(MVC)** — Controller → Service → Repository → Entity. 아직 포트/어댑터 분리 없음.

## 패키지 구조
- `domain/classroom` — 강의실·강의·좌석·예약 (관리자/일반 사용자 API 혼재)
- `domain/user` — 회원가입/탈퇴/비밀번호/소셜 로그인
- `domain/jwt` — 토큰 발급/재발급
- `domain/filter`, `domain/handler` — 인증 필터, 로그인 성공/로그아웃 핸들러
- `domain/global` — 전역 예외처리, MVC/JPA 설정
- `domain/util` — JWTUtil

## 핵심 컴포넌트
- **인증**: `JWTFilter` + `JWTUtil`(HS256, `.env` 주입) + `LoginSuccessHandler`/`SocialSuccessHandler`(네이버 OAuth2) + `RefreshTokenLogoutHandler`
- **DB**: Flyway가 스키마 관리(`V1__init.sql`), 프로필별(`local`/`docker`/`dev`/`prod`) datasource 분리
- **예외처리**: `CustomControllerAdvice`(`@RestControllerAdvice`)로 전역 처리
- **배포**: Docker 이미지 빌드 후 Docker Hub(`xxv211/seatops-backend`)로 배포, docker-compose로 MySQL과 번들

## 리팩토링 참고: 결합도가 높은 지점 (God Nodes)
실제 코드 의존관계 그래프에서 연결 수가 가장 많은 노드들입니다 — 헥사고날 전환 시 도메인 경계를 어디에 그을지 판단하는 데 참고할 만합니다.

| 순위 | 노드 | 연결 수 | 비고 |
|---|---|---|---|
| 1 | `UserEntity` | 55 | 거의 모든 도메인이 참조 — 결합의 중심 |
| 2 | `UserService` | 40 | Admin/Classroom/JWT/예약 등 다수 모듈에서 직접 호출 |
| 3 | `Lecture` | 33 | |
| 4 | `Seat` | 29 | |
| 5 | `Reservation` | 28 | |
| 6 | `ReservationRepository` | 28 | |
| 7 | `UserRepository` | 28 | |
| 8 | `JwtService` | 27 | Admin/스케줄러/OAuth2 등과 교차 결합 |
| 9 | `AdminController` | 23 | |
| 10 | `Classroom` | 22 | |

`UserEntity`, `UserService`, `JwtService`는 그래프상 "커뮤니티 간 다리(cross-community bridge)" 역할을 합니다 — User/Auth 관심사가 Admin, Classroom, Reservation 등 거의 모든 영역에 직접 얽혀있다는 뜻입니다. User 도메인을 별도 바운디드 컨텍스트로 뽑아낼 때 이 지점부터 포트(인터페이스) 경계를 그으면 좋을 것 같습니다.

## 책임이 섞여있는 모듈 (분리 후보)
graphify의 커뮤니티 응집도(cohesion) 분석 결과, 아래 모듈들은 "하나의 기능"이라기보다 여러 책임이 한 곳에 뭉쳐있는 것으로 나타났습니다 (응집도가 낮을수록 서로 관련 적은 코드가 한 군집에 섞여있을 가능성이 높음):

- **Admin Classroom Management** (응집도 0.06) — 관리자용 강의실/강의/좌석/예약 API가 한 컨트롤러 군에 몰려있음
- **JWT Auth & Security Filters** (응집도 0.07) — 인증 관련 코드가 여러 클래스에 흩어짐
- **Lecture & Seat Reservation Logic** (응집도 0.09) — 강의/좌석/예약 도메인 로직 경계가 불분명

## 더 살펴보고 싶다면
- `graphify-out/graph.html` — 브라우저에서 노드를 클릭하며 직접 탐색
- `graphify-out/GRAPH_REPORT.md` — 전체 분석 리포트(모든 커뮤니티, 제안 질문 등)
- 터미널에서 `graphify query "질문"`을 실행하면 그래프 기반으로 답변을 받을 수 있음 (예: `graphify query "UserEntity를 어떻게 분리할 수 있을까"`)
