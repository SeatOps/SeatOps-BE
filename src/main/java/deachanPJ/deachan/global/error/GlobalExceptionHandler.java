package deachanPJ.deachan.global.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import tools.jackson.core.JacksonException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 컨트롤러에서 나온 예외를 GlobalApiErrorResponse로 바꾼다.
 * 4xx는 스택 없이 WARN 한 줄, 5xx는 ERROR. 예외 메시지에는 사용자가 보낸 값이 섞일 수 있어 4xx 로그에 남기지 않는다.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private static final String WRONG_FORMAT = "형식이 올바르지 않습니다";
    private static final String REQUIRED = "필수값입니다";

    private final ErrorResponseFactory errorResponseFactory;

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleDomain(DomainException e, HttpServletRequest request) {
        ErrorCode errorCode = e.getErrorCode();
        if (errorCode.getHttpStatus().is5xxServerError()) {
            log.error("event=request_failed status={} reason={}",
                    errorCode.getHttpStatus().value(), errorCode.getCode(), e);
        } else {
            logRejected(errorCode);
        }
        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(errorResponseFactory.create(request, errorCode, e.getMessage(), e.getDetails()));
    }

    /** 401·403은 시큐리티의 EntryPoint·AccessDeniedHandler가 응답한다. 여기서는 그대로 넘긴다. */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void passToSecurity(RuntimeException e) {
        throw e;
    }

    /** @Valid 본문·쿼리 객체 */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleBind(BindException e, HttpServletRequest request) {
        return invalidInput(request, toInvalidFields(e));
    }

    /** 컨트롤러 파라미터에 직접 붙인 @Min 등 */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleMethodValidation(
            HandlerMethodValidationException e, HttpServletRequest request) {
        List<InvalidField> errors = new ArrayList<>();
        e.getBeanResults().forEach(result -> errors.addAll(toInvalidFields(result)));
        e.getValueResults().forEach(result -> {
            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                errors.add(new InvalidField(result.getMethodParameter().getParameterName(), error.getDefaultMessage()));
            }
        });
        return invalidInput(request, errors);
    }

    /** @Validated 를 붙인 클래스의 파라미터 검증 */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleConstraintViolation(
            ConstraintViolationException e, HttpServletRequest request) {
        return invalidInput(request, e.getConstraintViolations().stream()
                .map(violation -> {
                    String path = violation.getPropertyPath().toString();
                    return new InvalidField(path.substring(path.lastIndexOf('.') + 1), violation.getMessage());
                })
                .toList());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException e, HttpServletRequest request) {
        return invalidInput(request, List.of(new InvalidField(e.getParameterName(), REQUIRED)));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException e, HttpServletRequest request) {
        return invalidInput(request, List.of(new InvalidField(e.getName(), WRONG_FORMAT)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleNotReadable(
            HttpMessageNotReadableException e, HttpServletRequest request) {
        return invalidInput(request, unreadableFields(e));
    }

    /**
     * 서비스가 미리 막지 못한 DB 제약 위반. DB 메시지에 저장하려던 값(이메일 등)이 들어 있어 제약 이름만 남긴다.
     * 사용자에게 알려야 하는 중복이면 어댑터에서 잡아 ConflictException으로 바꾼다.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<GlobalApiErrorResponse> handleDataIntegrity(
            DataIntegrityViolationException e, HttpServletRequest request) {
        String constraint = e.getCause() instanceof org.hibernate.exception.ConstraintViolationException cause
                ? cause.getConstraintName()
                : "unknown";
        log.error("event=request_failed status=500 reason=DATA_INTEGRITY_VIOLATION constraint={}", constraint);
        return respond(request, CommonErrorCode.INTERNAL_ERROR);
    }

    /** 나머지 전부. Spring MVC가 상태를 정한 예외(404·405·415 등)는 그 상태를 쓰고, 그 밖에는 500이다. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<GlobalApiErrorResponse> handleOthers(Exception e, HttpServletRequest request) {
        if (e instanceof ErrorResponse springError && springError.getStatusCode().is4xxClientError()) {
            CommonErrorCode errorCode = CommonErrorCode.fromStatus(springError.getStatusCode().value());
            logRejected(errorCode);
            return ResponseEntity.status(errorCode.getHttpStatus())
                    .headers(HttpHeaders.copyOf(springError.getHeaders()))
                    .body(errorResponseFactory.create(request, errorCode));
        }
        log.error("event=request_failed status=500 reason=INTERNAL_ERROR", e);
        return respond(request, CommonErrorCode.INTERNAL_ERROR);
    }

    private ResponseEntity<GlobalApiErrorResponse> respond(HttpServletRequest request, ErrorCode errorCode) {
        return ResponseEntity.status(errorCode.getHttpStatus()).body(errorResponseFactory.create(request, errorCode));
    }

    private ResponseEntity<GlobalApiErrorResponse> invalidInput(HttpServletRequest request, List<InvalidField> errors) {
        CommonErrorCode errorCode = CommonErrorCode.INVALID_INPUT;
        log.warn("event=request_rejected status=400 reason={} fields={}",
                errorCode.getCode(), errors.stream().map(InvalidField::field).toList());
        return ResponseEntity.status(errorCode.getHttpStatus())
                .body(errorResponseFactory.create(request, errorCode, errorCode.getMessage(), Map.of("errors", errors)));
    }

    private void logRejected(ErrorCode errorCode) {
        log.warn("event=request_rejected status={} reason={}", errorCode.getHttpStatus().value(), errorCode.getCode());
    }

    private List<InvalidField> toInvalidFields(Errors errors) {
        List<InvalidField> fields = new ArrayList<>();
        for (FieldError error : errors.getFieldErrors()) {
            // 타입 변환 실패의 기본 문구에는 자바 클래스 이름과 입력값이 들어 있어 쓰지 않는다
            fields.add(new InvalidField(
                    error.getField(), error.isBindingFailure() ? WRONG_FORMAT : error.getDefaultMessage()));
        }
        // 클래스에 붙인 검증(시작 < 종료 등)은 특정 항목에 속하지 않는다
        errors.getGlobalErrors().forEach(error -> fields.add(new InvalidField(null, error.getDefaultMessage())));
        return fields;
    }

    /** JSON에서 타입이 틀린 필드 이름을 찾는다. 본문이 없거나 JSON 자체가 깨졌으면 빈 목록이다. */
    private List<InvalidField> unreadableFields(HttpMessageNotReadableException e) {
        if (!(e.getCause() instanceof JacksonException cause)) {
            return List.of();
        }
        String field = cause.getPath().stream()
                .map(JacksonException.Reference::getPropertyName)
                .filter(Objects::nonNull)
                .collect(Collectors.joining("."));
        return field.isEmpty() ? List.of() : List.of(new InvalidField(field, WRONG_FORMAT));
    }
}
