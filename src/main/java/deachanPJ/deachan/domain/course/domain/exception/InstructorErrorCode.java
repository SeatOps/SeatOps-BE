package deachanPJ.deachan.domain.course.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum InstructorErrorCode implements ErrorCode {

    INSTRUCTOR_NOT_FOUND(HttpStatus.NOT_FOUND, "강사를 찾을 수 없습니다"),

    INSTRUCTOR_NAME_DUPLICATED(HttpStatus.CONFLICT, "이미 등록된 강사입니다"),

    INSTRUCTOR_IN_USE(HttpStatus.CONFLICT, "이 강사를 쓰는 수업명이 있습니다. 수업명의 강사를 먼저 바꿔 주세요");

    /** 지금 이름 그대로 수정할 때 쓰는 INSTRUCTOR_NAME_DUPLICATED 문구 */
    public static final String SAME_NAME_MESSAGE = "중복된 이름으로 변경할 수 없습니다";

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }

    public static String inUseMessage(long courseCount) {
        return "이 강사를 쓰는 수업명 " + courseCount + "개가 있습니다. 수업명의 강사를 먼저 바꿔 주세요";
    }
}
