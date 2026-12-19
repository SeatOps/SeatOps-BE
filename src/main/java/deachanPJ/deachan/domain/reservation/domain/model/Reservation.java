package deachanPJ.deachan.domain.reservation.domain.model;

import java.time.LocalDateTime;

/** 저장된 예약. */
public record Reservation(Long id, Long academyId, Long sessionId, Long userId,
                          Long templateVersionId, Long seatId, String seatNumber,
                          LocalDateTime reservedAt) {
}
