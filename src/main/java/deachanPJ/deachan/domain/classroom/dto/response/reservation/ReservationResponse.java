package deachanPJ.deachan.domain.classroom.dto.response.reservation;

import deachanPJ.deachan.domain.classroom.entity.Reservation;
import lombok.Builder;

@Builder
public record ReservationResponse(
        Long reservationId,
        String message
) {
    // [변경] Long id 대신 Reservation 엔티티를 통째로 받음
    public static ReservationResponse from(Reservation reservation, String message) {
        return ReservationResponse.builder()
                .reservationId(reservation.getId())
                .message(message)
                .build();
    }
}
