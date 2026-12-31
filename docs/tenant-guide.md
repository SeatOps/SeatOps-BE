# 테넌트 기반 가이드: 새 도메인을 만들 때 지킬 것

> 대상: 백엔드 팀원 · 왜 이렇게 정했는지는 [rbac-design.md](rbac-design.md) 4~6장
> 따라 할 코드: `src/test/java/deachanPJ/deachan/sample/classroom` (테스트 전용 예시. 컨트롤러부터 리포지토리까지 다 있다)

## 1. 한눈에 보기

| 할 일 | 방법 | 빠뜨리면 |
|---|---|---|
| 로그인한 사람 받기 | `@CurrentUser LoginUser user` | - |
| 역할 검사 | 컨트롤러 메서드마다 `@PreAuthorize` | `ArchitectureTest` 실패 |
| 감사 대상 표시 | POST·PUT·PATCH·DELETE마다 `@Audited` | `ArchitectureTest` 실패 |
| 학원 격리 | 리포지토리 포트 메서드마다 `Long academyId` | `ArchitectureTest` 실패 |
| 다른 학원 데이터 | `NotFoundException` → **404** (403 아님) | 존재가 드러남 |
| 실패 응답 | `ErrorCode` enum + 공통 예외 | 500으로 나감 |

정지된 사용자·학원의 쓰기 차단(403), traceId, 요청 완료 로그, 401·403 응답은 자동이다. 도메인에서 할 일이 없다.

## 2. 컨트롤러

```java
@PostMapping
@PreAuthorize("hasRole('ACADEMY_ADMIN')")
@Audited(action = "CLASSROOM_CREATE", targetType = "CLASSROOM", target = "#result.id")
public ResponseEntity<ClassroomResponse> create(
        @CurrentUser LoginUser user, @Valid @RequestBody CreateClassroomRequest request) {
    Classroom classroom = classroomUseCase.create(user.academyId(), request.name());
    return ResponseEntity.status(HttpStatus.CREATED).body(ClassroomResponse.from(classroom));
}
```

- 학원 ID를 주소나 요청 본문으로 받지 않는다. 항상 `user.academyId()`를 쓴다.
- 서비스에는 `LoginUser`가 아니라 필요한 값(`academyId`, `userId`)만 넘긴다. 서비스에서 `SecurityContextHolder`를 보지 않는다.

| 누구에게 여나 | 적는 법 |
|---|---|
| 학원 관리자 | `@PreAuthorize("hasRole('ACADEMY_ADMIN')")` |
| 학생 | `@PreAuthorize("hasRole('STUDENT')")` |
| 관리자와 학생 | `@PreAuthorize("hasAnyRole('ACADEMY_ADMIN', 'STUDENT')")` |
| 슈퍼어드민 전용 | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| 로그인 없이 | `@PermitAllEndpoint` + `SecurityConfig` 공개 목록에 주소 추가 |

슈퍼어드민은 학원을 전환한 동안 `ACADEMY_ADMIN` 역할**만** 가진다. 그래서 관리자 API에 `SUPER_ADMIN`을 따로 적지 않고, 슈퍼어드민 전용 API는 전환하지 않은 토큰으로 부른다. `user.role()`과 감사 기록의 사용자는 전환 중에도 슈퍼어드민 그대로다.
공개 주소는 하나씩 적는다(`/api/auth/**`처럼 묶어 열지 않는다). 따라 할 예시는 `domain/auth`의 `AuthController`다. 쿠키로 판단하는 공개 API는 `AllowedOriginGuard`로 우리 프론트에서 온 요청인지도 확인한다.
전환하지 않은 슈퍼어드민은 관리자 API에서 403이므로, 관리자·학생 API에서 `user.academyId()`는 null이 아니다.

## 3. 포트에 academyId, 다른 학원은 404

```java
public interface ClassroomRepository {
    Optional<Classroom> findById(Long academyId, Long classroomId);   // academyId를 첫 번째로
    Classroom save(Classroom classroom);                              // 도메인 객체가 academyId를 가진다
}

// 서비스: 없는 ID와 다른 학원 ID를 구분하지 않는다
classroomRepository.findById(academyId, classroomId)
        .orElseThrow(() -> new NotFoundException(ClassroomErrorCode.CLASSROOM_NOT_FOUND));
```

- 어댑터는 `findByIdAndAcademyId(...)`처럼 **쿼리 조건에 academyId를 넣는다.** 자동으로 걸어 주는 필터는 없다.
- 요청 본문으로 받은 다른 리소스 ID(예: 회차 등록의 강의실 ID)도 같은 방법으로 내 학원 것인지 확인한다.
- 이름이 `save`로 시작하는 메서드만 검사에서 빠진다. 삭제·잠금 조회도 `academyId`를 받는다.
- 학원에 속하지 않는 조회(로그인 아이디로 찾기 등)는 `@NotTenantScoped(reason = "...")`로 이유를 적는다.

## 4. 실패 응답과 ErrorCode

도메인마다 enum 하나를 만든다. 프론트는 `code`로 분기하므로 공개한 뒤에는 이름을 바꾸지 않는다.

```java
@Getter
@RequiredArgsConstructor
public enum ClassroomErrorCode implements ErrorCode {
    CLASSROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "강의실을 찾을 수 없습니다"),
    CLASSROOM_IN_USE(HttpStatus.CONFLICT, "이 강의실을 사용 중인 수업이 있습니다");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }
}
```

| 예외 | 언제 |
|---|---|
| `NotFoundException` 404 | 없음, 다른 학원 것 |
| `ConflictException` 409 | 중복, 사용 중, 이미 처리됨 |
| `ForbiddenException` 403 | 역할은 맞지만 할 수 없음 |
| `UnauthorizedException` 401 | 로그인 정보가 없거나 쓸 수 없음 |
| `ValidationException` 400 | `@Valid`로 거르지 못한 입력값 오류 |
| `ServiceUnavailableException` 503 | Redis처럼 꼭 필요한 저장소를 쓸 수 없음 |

화면에 보여 줄 자료가 있으면 문구와 `details`를 함께 넘긴다.

```java
throw new ConflictException(ClassroomErrorCode.CLASSROOM_IN_USE,
        "진행 예정인 수업 2개가 이 강의실을 사용 중입니다", Map.of("sessions", sessions));
```

```json
{
  "timestamp": "2026-12-06T13:30:00", "status": 409, "code": "CLASSROOM_IN_USE",
  "message": "진행 예정인 수업 2개가 이 강의실을 사용 중입니다",
  "traceId": "8f3a2c1e9b7d4a10", "details": { "sessions": [ { "sessionId": 301 } ] }
}
```

- `@Valid` 오류는 자동으로 `400 INVALID_INPUT` + `details.errors[]`(`field`, `reason`)가 된다. `reason`은 애노테이션의 `message`이니 한국어로 적는다. 클래스에 붙인 검증(시작 < 종료 등)은 `field`가 `null`이다.
- `message`와 `details`는 그대로 응답에 나간다. 내부 정보나 남의 개인정보를 넣지 않는다.
- DB UNIQUE 위반을 그대로 두면 500이다. 사용자에게 알려야 하는 중복이면 어댑터에서 `DataIntegrityViolationException`을 잡아 `ConflictException`으로 바꾼다.

## 5. @Audited: 학원 전환 상태의 쓰기 기록

- 모든 쓰기 API에 붙이지만, **슈퍼어드민이 학원을 전환한 상태**일 때만 `audit_log`에 남는다.
- `target`은 대상 ID를 꺼내는 SpEL이다. 경로 변수는 `"#classroomId"`, 새로 만든 것은 응답 본문의 `"#result.id"`.
- 업무 변경과 **같은 트랜잭션**이다. 기록에 실패하면(예: `target` 오타) 업무 변경도 취소되고 500이 나간다.
- 그래서 서비스의 `@Transactional`에 `REQUIRES_NEW`를 쓰지 않는다. 따로 커밋되어 기록과 어긋난다.

## 6. 로그

```java
log.info("event=classroom_created classroomId={}", classroom.id());
log.warn("event=reservation_rejected sessionId={} reason={}", sessionId, "SEAT_TAKEN");
```

- 형식: `event={도메인}_{행위}[_{결과}] key=value reason=ENUM`
- `traceId, method, requestURI, clientIp, userId, academyId`는 모든 줄에 자동으로 붙는다. 메시지에 다시 쓰지 않는다.
- **절대 남기지 않는다:** 비밀번호, 토큰, 인증번호, 이메일 전체, 전화번호. 요청 객체를 통째로 찍지 않는다.
- 던진 예외는 공통 처리기가 남긴다(4xx는 WARN 한 줄, 5xx는 ERROR와 스택). 던지기 전에 또 남기지 않는다.
- 문의가 오면 응답의 `traceId`(헤더 `X-Trace-Id`와 같은 값)로 로그를 찾는다.
- prod는 한 줄 JSON, 나머지 환경은 사람이 읽는 패턴이다(`logback-spring.xml`).

## 7. @Monitored: 걸린 시간 측정

느려지면 곤란한 **서비스 메서드**에만 붙인다(좌석 예약 등).

```java
@Transactional
@Monitored(name = "reservation.processing.duration", domain = "reservation", action = "create")
public Reservation reserve(...) { ... }
```

성공·실패가 `outcome`, 예외 이름이 `exception` 태그로 나뉜다. 기록에 실패해도 요청은 그대로 진행된다.

## 8. 커밋 후 부수 작업

메일 발송, 세션 끊기, 캐시 삭제처럼 **커밋된 뒤에만** 해야 하는 일은 이벤트로 뺀다.

```java
// 서비스 (@Transactional 안)
eventPublisher.publishEvent(new ClassroomCreatedEvent(saved.id()));

// infrastructure/event
@Async(AsyncConfig.EVENT_EXECUTOR)
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onCreated(ClassroomCreatedEvent event) { ... }
```

- 롤백되면 실행되지 않는다. 사용자 응답도 기다리지 않는다.
- 실패해도 이미 커밋된 업무는 되돌아가지 않고 재시도도 없다. **반드시 함께 성공해야 하는 일은 이벤트로 빼지 말고 서비스에서 직접 호출한다.**
- 리스너에서 DB를 바꾸려면 `@Transactional(propagation = Propagation.REQUIRES_NEW)`를 붙인다.
- 이벤트에는 엔티티가 아니라 ID 같은 값만 담는다.
- 잡지 않은 예외는 `event=async_task_failed`로 스택까지 남는다. 메일 발송 예외처럼 메시지에 이메일이 들어 있으면 리스너에서 잡아 `reason`만 남긴다.

- 메일 발송은 `AsyncConfig.MAIL_EXECUTOR`를 쓴다. 대기열이 가득 차면 버리고 `mail.task.rejected`만 남긴다.

### 로그인 끊기

사용자 정지·승인 취소·역할 변경·학원 정지를 저장하는 서비스는 같은 트랜잭션에서 이 이벤트를 낸다. 커밋된 뒤 그 사용자들의 모든 기기가 로그아웃된다.

```java
eventPublisher.publishEvent(new UserSessionsRevokeRequested(List.of(userId)));
```

이미 나간 액세스 토큰은 만료(최대 1시간)까지 조회에 쓸 수 있고, 쓰기는 상태 재확인이 막는다. 끊기에 실패하면 `event=auth_sessions_revoke_failed`와 `auth_session_revoke_failed_total`로 남는다.

## 9. 현재 시각

`Clock` 빈을 주입받아 `LocalDateTime.now(clock)`을 쓴다. 한국 시간이고, 테스트에서는 `Clock.fixed(...)`로 고정한다.

## 10. 테스트

| 무엇 | 어떻게 | 예시 |
|---|---|---|
| 서비스 규칙 | Spring 없이 포트 mock, 학원 ID는 숫자로 | `SampleClassroomServiceTest` |
| API 계약 | `WebMvcTestSupport` 상속 + `@WebMvcTest(내Controller.class)` | `TenantApiContractTest` |
| 통합(핵심 시나리오만) | `IntegrationTestSupport` 상속 + `TenantFixture`로 데이터 준비 | `TenantIsolationIntegrationTest` |

### 로컬에서 돌릴 때

- 테스트 임시 폴더는 `build/tmp`다. 바꾸려면 `~/.gradle/gradle.properties`에 `seatopsTestTmpDir=경로`를 넣거나 환경변수 `SEATOPS_TEST_TMPDIR`를 쓴다. 저장소 경로에 한글이 있어 Mockito가 초기화에 실패할 때 영문 경로로 바꾼다.
- 프론트 주소(CORS)는 local·docker·dev에서 `http://localhost:5173`, `http://localhost:3000`이 기본값이다. prod는 `CORS_ALLOWED_ORIGINS`가 없으면 앱이 뜨지 않는다.

### 테스트 토큰

토큰은 `TestTokenIssuer`로 만든다. 예: `tokens.academyAdmin(71, 7)`, `tokens.student(72, 7)`, `tokens.switchedSuperAdmin(1, 7)`.
