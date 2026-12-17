package deachanPJ.deachan.global.error;

import org.springframework.http.HttpStatus;

/**
 * 실패 코드. 도메인마다 enum으로 구현한다(예: ClassroomErrorCode).
 * code는 프론트가 분기하는 값이라 한 번 공개하면 바꾸지 않고, message는 화면에 그대로 보여 줘도 되는 문구로 쓴다.
 */
public interface ErrorCode {

    String getCode();

    String getMessage();

    HttpStatus getHttpStatus();
}
