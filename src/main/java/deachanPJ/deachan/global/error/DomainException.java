package deachanPJ.deachan.global.error;

import lombok.Getter;

import java.util.Map;

/**
 * 업무 규칙 위반의 부모. 직접 쓰지 않고 NotFound/Conflict/Forbidden/Unauthorized/Validation 중 하나를 던진다.
 * HTTP 상태는 ErrorCode가 정한다. message와 details는 응답에 그대로 나가므로 내부 정보나 남의 개인정보를 넣지 않는다.
 */
@Getter
public abstract class DomainException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient Map<String, Object> details;

    protected DomainException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage(), Map.of());
    }

    protected DomainException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }
}
