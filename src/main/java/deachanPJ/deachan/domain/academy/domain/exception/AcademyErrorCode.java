package deachanPJ.deachan.domain.academy.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum AcademyErrorCode implements ErrorCode {

    ACADEMY_NOT_FOUND(HttpStatus.NOT_FOUND, "학원을 찾을 수 없습니다"),

    ACADEMY_NAME_DUPLICATED(HttpStatus.CONFLICT, "이미 등록된 학원입니다");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }
}
