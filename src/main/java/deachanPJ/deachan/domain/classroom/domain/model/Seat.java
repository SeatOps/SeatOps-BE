package deachanPJ.deachan.domain.classroom.domain.model;

/** 예약할 수 있는 좌석 하나 */
public record Seat(Long id, String seatNumber, int row, int col) {
}
