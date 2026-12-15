---
name: new-domain
description: SeatOps 백엔드에 새 비즈니스 도메인의 헥사고날 뼈대(Controller, Request/Response, Command, UseCase, Service, Domain 모델, Repository 포트, RepositoryAdapter, JPA 엔티티, MapStruct 매퍼, 도메인 예외, 서비스 단위 테스트)를 빈 TODO 상태로 만든다. "새 도메인 추가", "헥사고날 구조로 폴더 만들어줘", "new-domain"처럼 새 도메인 모듈을 시작할 때 사용한다. 업무 필드·로직은 지어내지 않는다. 기존 MVC 패키지(domain/classroom, domain/user 등)를 바꾸는 용도가 아니다.
---

# new-domain — 새 도메인 헥사고날 뼈대

새 도메인 **하나**의 계층 뼈대를 만든다. 흐름:

```text
Controller → Request/Command → UseCase → Service → Domain → Port/Adapter → Repository/JPA
```

## 전환기 규칙 (먼저 읽기)

기존 MVC 패키지(`domain/classroom`, `domain/user` 등)는 이 스킬로 바꾸지 않는다. 헥사고날 전환은 `refactor/{domain}/…` 브랜치에서 계획 승인 후에만 한다. 이 스킬은 **새 도메인**만 만든다. 새 코드가 기존 MVC 코드를 써야 하면 도메인에 인터페이스(포트)를 두고 어댑터에서 연결한다(스킬 범위 밖 — 사람에게 먼저 묻는다).

## 시작 전 확인

1. 도메인 이름 `{name}`(패키지, 소문자)과 애그리거트 이름 `{Aggregate}`(PascalCase)를 확인한다. 모르면 사용자에게 묻는다. 이름은 볼트 용어집(`$SEATOPS_VAULT`, 읽기 전용)을 따른다. 볼트를 못 읽으면 지어내지 말고 묻는다.
2. 이 작업은 새 파일이 3개 이상이다 → 팀 규칙상 **계획을 먼저 보여주고 승인**을 받는다(파일 목록 + 도메인 이름).
3. 실제 저장소 공통 코드 확인 (스킬이 가정하지 말고 매번 확인):
   - 예외·에러 응답: `deachanPJ.deachan.domain.global.CustomControllerAdvice`, `global.dto.ErrorResponse`, `global.exception.ReservationTimeException`. 공통 `ErrorCode`/`ResponseCode`/`GlobalApiResponse`/`CreatedAtEntity`/`MapStructConfig`는 **현재 없다**. 있는지 다시 찾아보고, 없으면 만들지 말고 아래 규칙대로 TODO로 둔다.
   - 응답 형식: 기존 컨트롤러는 `ResponseEntity<응답 record>`를 그대로 반환한다(성공 래퍼 없음).
   - `build.gradle`에 `mapstruct`, `mapstruct-processor`, `lombok-mapstruct-binding`이 있는지 확인한다. 없으면 만들지 말고 멈춘다(의존성 추가는 사람 승인 영역).

## 패키지 구조

루트: `deachanPJ.deachan.domain.{name}` (경로 `src/main/java/deachanPJ/deachan/domain/{name}/`)

| 패키지 | 내용 |
|---|---|
| `presentation.api` | `{Aggregate}Controller` — UseCase 인터페이스에만 의존 |
| `presentation.api.request` | `Create{Aggregate}Request` |
| `presentation.api.response` | `{Aggregate}Response` |
| `application.usecase` | `{Aggregate}CommandUseCase`(인바운드 포트), `Create{Aggregate}Command` |
| `application.service` | `{Aggregate}CommandService` — UseCase 구현, 트랜잭션 경계 |
| `domain.model` | `{Aggregate}` — 순수 도메인, JPA 애노테이션 없음 |
| `domain.repository` | `{Aggregate}Repository` — 아웃바운드 포트 |
| `domain.exception` | `{Aggregate}NotFoundException` |
| `infrastructure.persistence` | `{Aggregate}JpaEntity`, `{Aggregate}PersistenceMapper`(MapStruct), `SpringData{Aggregate}Repository`, `{Aggregate}RepositoryAdapter` |

패키지 이름은 `usecase`/`repository` 스타일이다. `port/in`·`port/out`은 쓰지 않는다. 한 도메인 안에서 섞지 않는다.

## 만드는 순서

코드는 [references/hexagonal-module-skeleton.md](references/hexagonal-module-skeleton.md)를 `{name}`/`{Aggregate}`/`{aggregate}`로 치환해서 만든다.

1. `domain.model` → `domain.repository` → `domain.exception`
2. `infrastructure.persistence` (JpaEntity, MapStruct 매퍼, SpringData 인터페이스, Adapter)
3. `application.usecase` → `application.service`
4. `presentation.api` (Controller, Request, Response)
5. 서비스 단위 테스트 `src/test/java/.../{name}/application/service/{Aggregate}CommandServiceTest.java` (Mockito, Spring 없이, 포트 mock)
6. `.\gradlew.bat compileJava compileTestJava` 통과 확인(Windows PowerShell. macOS/Linux는 `./gradlew`). 서비스 단위 테스트는 `.\gradlew.bat test --tests "*{Aggregate}CommandServiceTest"`. Windows 사용자 폴더에 한글이 있어 Mockito가 `MockMaker` 초기화 오류를 내면, 테스트를 돌리는 셸에서 `TMP`/`TEMP`를 영문 경로로 바꾼 뒤 다시 돌린다(코드 문제가 아님).

## 규칙

- **빈 뼈대만.** 사용자가 말한 필드·로직만 채운다. 상태 enum, 검증, 조회 메서드, 컬럼은 지어내지 않고 `// TODO:`로 둔다.
- 도메인 모델은 JPA 엔티티와 분리한다(필드가 같아 보여도). 도메인 모델 생성자는 private, `create`(신규)·`reconstruct`(DB 복원) 정적 팩토리. 상태 변경은 도메인 메서드로.
- Service는 JPA를 모른다(`{Aggregate}Repository` 포트에만 의존). Controller는 UseCase 인터페이스에만 의존.
- MapStruct 매퍼: `@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)`. 매핑 누락은 컴파일 오류로 잡는다. 공통 `MapStructConfig`는 아직 없으므로 새로 만들지 않는다(필요하면 팀에 제안).
- 예외: 도메인 예외는 `RuntimeException`을 상속한다. HTTP 상태(404 등) 매핑은 `CustomControllerAdvice` 수정이 필요한데 현재 `RuntimeException`은 400으로 처리된다 → 뼈대에는 `// TODO: HTTP 상태 매핑`만 남기고, 실제 매핑은 사람에게 확인받고 따로 한다. 공통 `ErrorCode` enum을 지어내지 않는다.
- 응답: 기존처럼 `ResponseEntity<응답 record>`. 공통 응답 래퍼를 지어내지 않는다.
- 주석은 한국어.

## 승인이 필요한 것 (만들거나 건드리기 전에 멈추고 묻기)

- **Flyway 마이그레이션**: 모든 환경이 `ddl-auto: validate`라서 JPA 엔티티를 만들면 테이블 없이는 앱이 뜨지 않는다. 마이그레이션(`src/main/resources/db/migration/common/V*.sql` 새 파일)은 승인 후에만 추가한다. 기존 `V*.sql`은 절대 수정하지 않는다. 뼈대 단계에서는 만들지 않고 TODO로 보고한다.
- **API 계약**(URL, 요청/응답 필드), **Security 설정**(`SecurityConfig`의 경로 권한), **인증·JWT**, **의존성**. 컨트롤러의 URL과 권한 처리는 `// TODO:`로 둔다. 새 경로는 `SecurityConfig`에서 `anyRequest().authenticated()`로 떨어진다는 점을 보고에 적는다.
- 다른 도메인과의 연동 포트, 조회(Query) 쪽 UseCase, 스케줄러는 기본으로 만들지 않는다.

## 끝나면 보고

생성한 파일 목록, 컴파일·테스트 결과(미실행이면 "미실행"), TODO로 남긴 곳(필드, URL/권한, 마이그레이션, 예외 HTTP 매핑)을 짧게 알린다. 커밋·푸시는 하지 않는다(사람이 diff 확인 후 직접).
