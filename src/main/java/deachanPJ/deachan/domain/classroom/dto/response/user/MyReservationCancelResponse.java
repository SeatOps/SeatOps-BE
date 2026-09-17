package deachanPJ.deachan.domain.classroom.dto.response.user;

public record MyReservationCancelResponse(
        Long reservationId,
        String message
) {
    public static MyReservationCancelResponse of(Long id) {
        return new MyReservationCancelResponse(id, "예약이 정상적으로 취소되었습니다.");
    }
}
