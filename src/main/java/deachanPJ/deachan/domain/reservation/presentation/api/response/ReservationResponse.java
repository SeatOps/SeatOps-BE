package deachanPJ.deachan.domain.reservation.presentation.api.response;

import deachanPJ.deachan.domain.reservation.domain.model.Reservation;

import java.time.LocalDateTime;

public record ReservationResponse(Long reservationId, Long sessionId, Long seatId,
                                  String seatNumber, LocalDateTime reservedAt) {

    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(reservation.id(), reservation.sessionId(), reservation.seatId(),
                reservation.seatNumber(), reservation.reservedAt());
    }
}
