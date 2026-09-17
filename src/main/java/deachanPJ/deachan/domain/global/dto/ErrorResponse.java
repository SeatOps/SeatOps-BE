package deachanPJ.deachan.domain.global.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;

@Getter
@JsonInclude(JsonInclude.Include.NON_NULL) // 값이 null인 필드는 JSON 응답에서 제외됨
public class ErrorResponse {
    private final String message;
    private String field; // (선택) 에러가 발생한 필드명
    private String code;  // (선택) 에러 코드

    // 생성자 1: 메시지만 있는 경우
    public ErrorResponse(String message) {
        this.message = message;
    }

    // 생성자 2: 메시지 + 필드명 (유효성 검사 등)
    public ErrorResponse(String message, String field) {
        this.message = message;
        this.field = field;
    }

    // 생성자 3: 메시지 + 에러코드 + 필드 (필요시 사용)
    public ErrorResponse(String message, String code, String field) {
        this.message = message;
        this.code = code;
        this.field = field;
    }

    // 팩토리 메서드: 에러 코드가 있는 경우를 위해 (ReservationTimeException용)
    public static ErrorResponse withCode(String message, String code) {
        ErrorResponse response = new ErrorResponse(message);
        response.code = code;
        return response;
    }
}