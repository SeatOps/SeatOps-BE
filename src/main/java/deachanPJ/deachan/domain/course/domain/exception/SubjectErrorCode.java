package deachanPJ.deachan.domain.course.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum SubjectErrorCode implements ErrorCode {

    SUBJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "과목을 찾을 수 없습니다"),

    SUBJECT_NAME_DUPLICATED(HttpStatus.CONFLICT, "이미 있는 과목입니다"),

    SUBJECT_HAS_COURSES(HttpStatus.CONFLICT, "이 과목에 수업명이 있습니다. 수업명을 먼저 삭제하거나 다른 과목으로 옮겨주세요");

    /** 지금 이름 그대로 수정할 때 쓰는 SUBJECT_NAME_DUPLICATED 문구 */
    public static final String SAME_NAME_MESSAGE = "중복된 이름으로 변경할 수 없습니다";

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }

    public static String hasCoursesMessage(long courseCount) {
        return "이 과목에 수업명 " + courseCount + "개가 있습니다. 수업명을 먼저 삭제하거나 다른 과목으로 옮겨주세요";
    }
}
