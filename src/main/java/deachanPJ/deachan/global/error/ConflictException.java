package deachanPJ.deachan.global.error;

import java.util.Map;

/** 409. 중복, 이미 처리됨, 사용 중이라 지울 수 없음. */
public class ConflictException extends DomainException {

    public ConflictException(ErrorCode errorCode) {
        super(errorCode);
    }

    public ConflictException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(errorCode, message, details);
    }
}
