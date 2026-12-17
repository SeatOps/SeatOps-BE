package deachanPJ.deachan.global.error;

import java.util.Map;

/** 401. 로그인 정보가 없거나 쓸 수 없음. */
public class UnauthorizedException extends DomainException {

    public UnauthorizedException(ErrorCode errorCode) {
        super(errorCode);
    }

    public UnauthorizedException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(errorCode, message, details);
    }
}
