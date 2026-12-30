package deachanPJ.deachan.domain.classroom.domain.exception;

import deachanPJ.deachan.global.error.InvalidField;
import deachanPJ.deachan.global.error.ValidationException;

import java.util.List;
import java.util.Map;

/** 400. 배치 규칙 위반. 걸린 칸을 details.errors에 모두 담음 */
public class InvalidLayoutException extends ValidationException {

    public InvalidLayoutException(ClassroomErrorCode errorCode, String message, List<InvalidField> errors) {
        super(errorCode, message, Map.of("errors", errors));
    }
}
