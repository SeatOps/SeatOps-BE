package deachanPJ.deachan.domain.reservation.domain.exception;

import deachanPJ.deachan.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ReservationErrorCode implements ErrorCode {
    RESERVATION_NOT_OPEN(HttpStatus.BAD_REQUEST, "예약 기간이 아직 열리지 않았습니다"),
    RESERVATION_CLOSED(HttpStatus.BAD_REQUEST, "예약이 마감되었습니다"),
    SEAT_BLOCKED(HttpStatus.BAD_REQUEST, "예약할 수 없는 좌석입니다"),
    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "수업을 찾을 수 없습니다"),
    SEAT_ALREADY_RESERVED(HttpStatus.CONFLICT, "이미 예약된 좌석입니다. 다른 좌석을 골라 주세요"),
    ALREADY_RESERVED_SESSION(HttpStatus.CONFLICT, "이미 예약한 수업입니다. 좌석을 바꾸려면 마이페이지에서 변경해 주세요"),
    LAYOUT_CHANGED(HttpStatus.CONFLICT, "좌석 배치가 바뀌었습니다. 새로고침 후 다시 골라 주세요");

    private final HttpStatus httpStatus;
    private final String message;

    @Override
    public String getCode() {
        return name();
    }
}
