package deachanPJ.deachan.global.error;

import java.util.Map;

/** 403. 로그인은 했지만 할 수 없는 일. */
public class ForbiddenException extends DomainException {

    public ForbiddenException(ErrorCode errorCode) {
        super(errorCode);
    }

    public ForbiddenException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(errorCode, message, details);
    }
}
