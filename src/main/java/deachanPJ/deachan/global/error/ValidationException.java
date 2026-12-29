package deachanPJ.deachan.global.error;

import java.util.Map;

/** 400. 애노테이션으로 거르지 못한 입력값 오류. */
public class ValidationException extends DomainException {

    public ValidationException(ErrorCode errorCode) {
        super(errorCode);
    }

    public ValidationException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(errorCode, message, details);
    }
}
