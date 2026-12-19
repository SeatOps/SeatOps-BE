package deachanPJ.deachan.domain.reservation.domain.repository;

import deachanPJ.deachan.domain.reservation.domain.model.Reservation;
import deachanPJ.deachan.domain.reservation.domain.model.ReservationSeat;
import deachanPJ.deachan.domain.reservation.domain.model.ReservationSession;

import java.util.Optional;

/** 학원 ID를 쿼리 조건에 넣어 다른 학원의 데이터를 숨긴다. */
public interface ReservationRepository {
    Optional<ReservationSession> findSession(Long academyId, Long sessionId);
    boolean isEnrolled(Long academyId, Long userId, Long courseId);
    Optional<ReservationSeat> findSeat(Long academyId, Long templateVersionId, Long seatId);
    boolean isSeatOwnedByAcademy(Long academyId, Long seatId);
    boolean isBlocked(Long academyId, Long sessionId, Long seatId);
    boolean existsByUser(Long academyId, Long sessionId, Long userId);
    boolean existsBySeat(Long academyId, Long sessionId, Long seatId);
    Reservation save(Reservation reservation);
}
