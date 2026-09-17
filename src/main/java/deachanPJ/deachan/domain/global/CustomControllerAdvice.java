package deachanPJ.deachan.domain.global;


import deachanPJ.deachan.domain.global.dto.ErrorResponse;
import deachanPJ.deachan.domain.global.exception.ReservationTimeException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class CustomControllerAdvice {

    /**
     * [403 Forbidden] 접근 권한 없음
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("[Exception] 접근 권한 거부 - Message: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(new ErrorResponse(ex.getMessage()));
    }

    /**
     * [400 Bad Request] 잘못된 요청 (통합됨)
     * - 기존의 Map 반환 로직을 ErrorResponse DTO로 변환
     * - "따닥" 클릭, 유효성 검사 실패 등 모두 여기서 처리
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException ex) {
        String message = ex.getMessage();
        log.warn("[Exception] 잘못된 요청 (IllegalArgument) - Message: {}", message);

        String field = null;

        // 메시지에 따른 필드 매핑 로직 (기존 로직 유지)
        if (message.contains("출결번호")) {
            field = "attendanceNumber";
        } else if (message.contains("유저가 존재") || message.contains("이미 가입")) {
            field = "username";
        } else if (message.contains("비밀번호")) {
            field = "passwordConfirm";
        }

        // field가 null이면 메시지만, 있으면 field도 같이 JSON에 포함됨
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(message, field));
    }

    /**
     * [400 Bad Request] 예약 시간 예외
     */
    @ExceptionHandler(ReservationTimeException.class)
    public ResponseEntity<ErrorResponse> handleReservationTimeException(ReservationTimeException ex) {
        log.warn("[Exception] 예약 시간 오류 - Message: {}, Code: {}", ex.getMessage(), ex.getErrorCode());

        // 메시지와 에러 코드를 담아서 반환
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.withCode(ex.getMessage(), ex.getErrorCode()));
    }

    /**
     * [400 Bad Request] 기타 런타임 에러
     * - 예상을 빗나간 로직 오류일 수 있으므로 ERROR 레벨로 스택트레이스 기록
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(RuntimeException ex) {
        log.error("[Exception] 알 수 없는 런타임 에러 발생", ex); // 스택트레이스 포함

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(ex.getMessage()));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFoundException(NoResourceFoundException ex) {
        log.warn("[Exception] 존재하지 않는 URL 요청 - {}", ex.getResourcePath());
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("요청하신 URL을 찾을 수 없습니다."));
    }

    /**
     * [500 Internal Server Error] 시스템 내부 오류
     * - 최상위 예외 처리 (NullPointer, DB connection fail 등)
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception e, HttpServletRequest request) {
        // [중요] 시스템 에러는 요청 URL과 전체 스택트레이스를 남겨야 원인 파악 가능
        log.error("[Error] 시스템 내부 오류 발생 - URL: {}, Message: {}", request.getRequestURI(), e.getMessage(), e);

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("시스템 내부 오류가 발생했습니다. 관리자에게 문의하세요."));
    }
}
