package deachanPJ.deachan.global.error;

import java.util.Map;

/** 404. 없는 리소스이거나 다른 학원 리소스일 때. 둘을 구분해 알려 주지 않는다. */
public class NotFoundException extends DomainException {

    public NotFoundException(ErrorCode errorCode) {
        super(errorCode);
    }

    public NotFoundException(ErrorCode errorCode, String message, Map<String, Object> details) {
        super(errorCode, message, details);
    }
}
