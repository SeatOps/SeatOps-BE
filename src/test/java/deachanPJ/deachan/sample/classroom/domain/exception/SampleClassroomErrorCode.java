package deachanPJ.deachan.sample.classroom.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import org.springframework.http.HttpStatus;

public enum SampleClassroomErrorCode implements ErrorCode {

    SAMPLE_CLASSROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "강의실을 찾을 수 없습니다"),
    SAMPLE_CLASSROOM_IN_USE(HttpStatus.CONFLICT, "이 강의실을 사용 중인 수업이 있습니다");

    private final HttpStatus httpStatus;
    private final String message;

    SampleClassroomErrorCode(HttpStatus httpStatus, String message) {
        this.httpStatus = httpStatus;
        this.message = message;
    }

    @Override
    public String getCode() {
        return name();
    }

    @Override
    public String getMessage() {
        return message;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
