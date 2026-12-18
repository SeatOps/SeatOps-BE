# SeatOps 공통 응답·예외 처리 설계안

> 상태: 구현 전 설계 · 기준: SeatOps Obsidian `02 설계/API 명세서/API 명세서 개요` 및 개별 API 노트(2026-12-16 승인)
> 범위: ver02/ERD v3의 일반 HTTP JSON API, 입력 검증, 업무 예외, 인증·인가 오류
> 이 문서는 계약과 구현 방향을 정리한다. 현재 코드에 적용됐다는 뜻은 아니다. 볼트 위치는 `SEATOPS_VAULT`로 찾는다.

## 1. 결정 요약

- **성공 응답에는 전역 포장을 씌우지 않는다.** HTTP 상태와 각 API 노트의 Response Body가 계약이다. `ApiResponse(message, data)`와 성공 코드 enum은 만들지 않는다.
- **실패 응답만 `GlobalApiErrorResponse`로 통일한다.** 필드는 `timestamp`, `status`, `code`, `message`, `traceId`, `details`다.
- `code`는 `INVALID_INPUT`, `SEAT_ALREADY_RESERVED`처럼 **대문자 스네이크** 값을 사용한다. HTTP 상태와 업무별 코드는 해당 API 노트가 정한다.
- 글로벌은 공통 실패 코드, 업무 예외의 상위 타입, 전역 처리, 필터 응답 작성 기능을 맡는다. 도메인별 오류 코드는 도메인에 둔다. 이는 계약을 구현하기 위한 클래스 구성 제안이다.
- 현재 `ADMIN/USER/GUEST`와 네이버 OAuth2 코드는 레거시다. 신규·전환 대상은 ERD v3의 `SUPER_ADMIN/ACADEMY_ADMIN/STUDENT`, 자체 로그인을 따른다.

## 2. HTTP 계약

### 성공: API별 원래 본문

좌석 예약 생성은 HTTP `201 Created`와 아래 본문을 반환한다(`좌석 예약` API 노트).

```json
{
  "reservationId": 9001,
  "sessionId": 300,
  "seatId": 5012,
  "seatNumber": "12",
  "reservedAt": "2026-11-30T17:00:01"
}
```

로그인은 HTTP `200 OK`와 `accessToken`, `role` 본문을 반환하고, 리프레시 토큰은 해당 API 노트의 `Set-Cookie` 계약을 따른다. 페이징 목록은 `PageResponse` 또는 `SliceResponse`, 전체 목록은 API별 이름이 붙은 필드(예: `subjects`)를 사용한다. 예약 취소처럼 API 노트가 `204 No Content`로 정한 경우 본문을 보내지 않는다. 메시지 필드가 필요한 API라면 **그 API 노트에서 정한다**.

### 실패: 공통 본문

```json
{
  "timestamp": "2026-12-06T13:30:00",
  "status": 409,
  "code": "SEAT_ALREADY_RESERVED",
  "message": "이미 예약된 좌석입니다. 다른 좌석을 골라 주세요",
  "traceId": "8f3a2c1e9b7d4a10",
  "details": {}
}
```

`status`는 실제 HTTP 상태와 같아야 한다. `timestamp`는 **한국 시간의 ISO-8601 표기이며 시간대 표기가 없다**(볼트 공통 규칙). `traceId`는 서버 로그와 오류 응답을 연결하는 값이다. 별도의 응답 헤더는 현재 API 계약에 없으므로 필수 조건으로 추가하지 않는다. 추가 자료가 없으면 `details`는 `{}`다. 자료가 있을 때의 키와 구조는 해당 API 노트에 적힌 대로 고정한다. 스택 트레이스, SQL, 내부 클래스명, 비밀번호, 토큰, 타인의 개인정보는 응답에 넣지 않는다.

입력 검증 실패는 HTTP `400`, 코드 `INVALID_INPUT`, `details.errors[]`의 `{field, reason}`으로 표현한다. 필드 오류가 여러 개면 배열에 모두 담는다.

```json
{
  "timestamp": "2026-12-06T13:30:00",
  "status": 400,
  "code": "INVALID_INPUT",
  "message": "입력값이 올바르지 않습니다",
  "traceId": "8f3a2c1e9b7d4a10",
  "details": {
    "errors": [{"field": "seatId", "reason": "좌석은 필수입니다"}]
  }
}
```

### 공통 실패와 예약 예시

| 상황 | HTTP | code | 기준 |
|---|---:|---|---|
| 입력 형식 오류 | 400 | `INVALID_INPUT` | API 명세서 개요 |
| 인증 없음·토큰 만료 | 401 | `UNAUTHORIZED` | API 명세서 개요 |
| 역할 권한 없음 | 403 | `FORBIDDEN` | API 명세서 개요 |
| 계정·학원 정지 | 403 | `ACCOUNT_SUSPENDED` / `ACADEMY_SUSPENDED` | API 명세서 개요 |
| 없는 리소스·다른 학원 리소스 | 404 | API별 `*_NOT_FOUND` | API 명세서 개요 |
| 예상 못 한 서버 오류 | 500 | `INTERNAL_ERROR` | API 명세서 개요 |
| 예약 오픈 전·마감·좌석 차단 | 400 | `RESERVATION_NOT_OPEN` / `RESERVATION_CLOSED` / `SEAT_BLOCKED` | 좌석 예약 |
| 좌석 선점·같은 회차 중복 예약 | 409 | `SEAT_ALREADY_RESERVED` / `ALREADY_RESERVED_SESSION` | 좌석 예약 |
| 좌석 배치 변경 | 409 | `LAYOUT_CHANGED` | 좌석 예약 |

코드의 문구는 바뀔 수 있으나 `code`는 프론트 분기값이므로 계약 변경 절차를 거친다. 표에 없는 업무 코드를 임의로 발급하지 않고 해당 API 노트를 확인한다. 인증·로그인 전용 오류(`LOGIN_FAILED`, `LOGIN_LOCKED` 등)도 `로그인 API` 노트의 상태와 코드를 따른다.

## 3. 현재 코드와 목표의 차이

| 현재 구현 | 목표 계약 |
|---|---|
| `ReservationController`가 `ReservationResponse(reservationId, message)`를 직접 반환하고, 목록·문자열·Boolean·Map 성공 본문이 섞여 있음 | API별 승인된 Response Body로 전환. 좌석 예약은 `sessionId`, `seatId`, `seatNumber`, `reservedAt` 포함 |
| `ErrorResponse`는 `message` 필수, `code`·`field` 선택 | `GlobalApiErrorResponse`의 여섯 필드 사용. `field`는 `details.errors[]`로 이동 |
| `ReservationTimeException`은 `NOT_OPEN_YET`·`CLOSED`를 반환하고 처리기는 400 고정 | API 노트의 `RESERVATION_NOT_OPEN`·`RESERVATION_CLOSED`와 HTTP 400 사용 |
| `CustomControllerAdvice`가 예상 못 한 `RuntimeException`을 400과 내부 예외 메시지로 응답 | 예상 못 한 오류는 500 `INTERNAL_ERROR`, 공개용 문구만 반환. 원인은 서버 로그에 기록 |
| `SecurityConfig`의 401·403은 `sendError`, JWT는 `{error: ...}`, 로그인 실패는 `{message, code}` | 필터 경로도 같은 `GlobalApiErrorResponse`를 직접 작성 |

기존 컨트롤러와 필터를 한 번에 바꾸면 프론트 계약이 깨질 수 있다. 이 문서는 **ver02 목표 계약**을 정하며, 레거시 엔드포인트의 전환 일정은 프론트와 합의해 별도 추적한다.

## 4. 구현 방향

다음은 API 계약을 만족시키기 위한 **제안 구조**다. 클래스 파일 분리나 메서드 이름까지 볼트가 승인한 것은 아니다.

```text
domain/global/api/GlobalApiErrorResponse
domain/global/api/ErrorCode, CommonErrorCode
domain/global/exception/BusinessException
domain/global/api/GlobalExceptionHandler, ApiErrorWriter, TraceIdFilter
domain/classroom/reservation/ReservationErrorCode
```

1. 컨트롤러는 API별 성공 DTO와 HTTP 상태를 그대로 반환한다. 공통 성공 포장이나 모든 응답을 자동으로 감싸는 `ResponseBodyAdvice`는 도입하지 않는다.
2. 서비스는 정해진 도메인 `ErrorCode`를 담은 `BusinessException`을 던진다. 도메인 고유 원인 정보나 생성 규칙이 필요할 때만 자식 예외를 둔다.
3. 전역 처리기는 업무 예외의 HTTP 상태·코드·문구를 유지하고, 검증·JSON 파싱·누락 파라미터 오류를 `INVALID_INPUT`으로 변환한다. 예상 못 한 오류는 `INTERNAL_ERROR` 500으로 숨긴다. DB 제약 충돌은 제약의 의미를 확인할 수 있을 때만 해당 업무 코드로 변환한다.
4. Security/JWT/Login 필터의 오류는 전역 `ControllerAdvice`에 도달하지 않으므로 공통 오류 작성기를 사용한다. 로그인 성공의 토큰 본문·쿠키 위치는 `로그인 API` 계약을 따른다.
5. 요청별 `traceId`를 생성해 필터·처리기·로그에서 공유하고 요청 종료 시 MDC를 비운다. 인증 필터 오류에도 ID가 있으려면 앞단에서 생성해야 한다. ID 생성 형식과 선택적 헤더 노출은 구현 세부 사항이며, 응답 본문과 로그의 일치가 계약이다.

파일 다운로드·이미지·스트림의 성공은 원본 콘텐츠를 유지하고 실패만 공통 오류 JSON으로 보낸다. 리다이렉트와 WebSocket/STOMP는 각 계약을 따르며, Actuator·정적 리소스에는 일반 API 응답 형식을 적용하지 않는다.

## 5. 전환·검증 순서

1. 프론트와 API별 성공 본문, 공통 실패 본문, 오류 코드·HTTP 상태, 전환 시점을 확인한다. 특히 레거시 `NOT_OPEN_YET`·`CLOSED` 사용처와 신규 코드 매핑을 확인한다.
2. 공통 오류 DTO·코드·예외 처리·필터 작성기와 traceId 경로를 만들고, 입력 오류·401·403·500을 같은 JSON으로 검증한다.
3. 예약 → 수업·회차 → 회원·수강 → 관리자 API 순서로 도메인 오류와 성공 DTO를 API 노트에 맞춘다. URL·필드·상태 변경은 승인 후 진행한다.
4. OpenAPI 예시와 프론트 공통 클라이언트를 갱신하고 가입·로그인·강의 조회·예약·취소를 회귀 검증한다.

완료 조건: 일반 JSON API의 성공 본문이 각 API 노트와 일치하고, 모든 일반 JSON 오류가 공통 여섯 필드와 해당 HTTP 상태·코드를 사용한다. 입력 오류의 `details.errors[]`, 인증 필터의 401·403, 예상 못 한 오류의 500·내부 정보 비노출, 오류 본문과 로그의 `traceId` 일치, 204·파일·리다이렉트·WebSocket의 기존 계약을 테스트한다. 신규·변경 API 계약에는 `@WebMvcTest`, 업무 규칙에는 Spring 없는 서비스 단위 테스트를 추가한다.

## 구현 전 확인할 사항

- 프론트가 레거시 응답 본문과 `NOT_OPEN_YET`·`CLOSED` 코드에 의존하는지 확인하고 전환 순서를 합의한다.
- 인증·DB 오류의 `details`에는 각 API 노트가 허용한 안전한 정보만 넣는다.
- 볼트 API 명세와 코드가 다를 때는 어느 쪽에도 임의로 맞추지 않고 사람에게 불일치를 보고한다.
