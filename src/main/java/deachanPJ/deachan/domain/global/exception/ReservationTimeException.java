package deachanPJ.deachan.domain.global.exception;

import lombok.Getter;

@Getter
public class ReservationTimeException extends RuntimeException {

    private final String errorCode; // 프론트엔드 식별용 코드 (예: NOT_OPEN, CLOSED)

    public ReservationTimeException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }
}