package deachanPJ.deachan.domain.reservation.domain.model;

import java.time.LocalDateTime;

/** 예약 시점에 필요한 회차 정보. */
public record ReservationSession(
        Long id, Long academyId, Long courseId, Long templateVersionId,
        LocalDateTime reservationOpenAt, LocalDateTime reservationCloseAt) {
}
