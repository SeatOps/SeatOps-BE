package deachanPJ.deachan.domain.reservation.application.usecase;

public record ReserveSeatCommand(Long academyId, Long userId, Long sessionId, Long seatId) {
}
