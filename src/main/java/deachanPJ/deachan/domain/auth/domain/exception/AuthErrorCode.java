package deachanPJ.deachan.domain.auth.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AuthErrorCode implements ErrorCode {

    /** 입구와 역할이 맞지 않을 때도 쓴다. 계정 종류가 드러나지 않게 구분하지 않는다 */
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 일치하지 않습니다"),
    LOGIN_LOCKED(HttpStatus.LOCKED, "로그인에 5회 실패해 30분 동안 로그인할 수 없습니다"),
    ACCOUNT_PENDING(HttpStatus.FORBIDDEN, "관리자 승인을 기다리고 있습니다. 승인 후 로그인할 수 있습니다"),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요"),
    AUTH_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 로그인 정보를 확인할 수 없습니다. 잠시 후 다시 시도해 주세요"),
    INVALID_EMAIL_CODE(HttpStatus.BAD_REQUEST, "인증번호가 올바르지 않거나 만료되었습니다"),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "3분 후에 다시 요청해 주세요"),
    DAILY_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 인증번호 요청 횟수를 넘었습니다. 내일 다시 시도해 주세요"),
    TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "인증번호를 5회 틀렸습니다. 인증번호를 다시 받아 주세요"),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "입력한 정보와 일치하는 회원이 없습니다");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }
}
