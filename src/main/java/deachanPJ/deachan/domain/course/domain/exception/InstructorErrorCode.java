package deachanPJ.deachan.domain.course.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum InstructorErrorCode implements ErrorCode {

    INSTRUCTOR_NAME_DUPLICATED(HttpStatus.CONFLICT, "이미 등록된 강사입니다");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }
}
