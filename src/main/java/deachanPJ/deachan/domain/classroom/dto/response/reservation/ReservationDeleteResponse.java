package deachanPJ.deachan.domain.classroom.dto.response.reservation;


public record ReservationDeleteResponse(
        Long reservationId,
        String message
) {
    public static ReservationDeleteResponse of(Long reservationId) {
        return new ReservationDeleteResponse(reservationId, "예약이 정상적으로 취소되었습니다.");
    }
}
