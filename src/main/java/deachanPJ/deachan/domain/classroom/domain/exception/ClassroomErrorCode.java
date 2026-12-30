package deachanPJ.deachan.domain.classroom.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ClassroomErrorCode implements ErrorCode {
    CLASSROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "강의실을 찾을 수 없습니다"),
    LAYOUT_NOT_FOUND(HttpStatus.NOT_FOUND, "배치를 찾을 수 없습니다"),
    CLASSROOM_NAME_DUPLICATED(HttpStatus.CONFLICT, "이미 있는 강의실 이름입니다"),
    INVALID_LAYOUT(HttpStatus.BAD_REQUEST, "배치가 올바르지 않습니다"),
    SEAT_COUNT_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "좌석은 1~300석까지 만들 수 있습니다"),
    DUPLICATE_SEAT_NUMBER(HttpStatus.BAD_REQUEST, "좌석 번호가 중복됩니다"),
    SEAT_MERGE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "좌석은 합칠 수 없습니다");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }
}
