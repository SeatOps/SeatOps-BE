package deachanPJ.deachan.domain.reservation.application.service;

import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatCommand;
import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatUseCase;
import deachanPJ.deachan.domain.reservation.domain.exception.ReservationErrorCode;
import deachanPJ.deachan.domain.reservation.domain.model.Reservation;
import deachanPJ.deachan.domain.reservation.domain.model.ReservationSeat;
import deachanPJ.deachan.domain.reservation.domain.model.ReservationSession;
import deachanPJ.deachan.domain.reservation.domain.model.SeatGuardLease;
import deachanPJ.deachan.domain.reservation.domain.repository.ReservationRepository;
import deachanPJ.deachan.domain.reservation.domain.repository.SeatGuardRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.global.error.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/** 예약의 최종 판정은 DB 유니크 제약이 맡는다. */
@Service
@RequiredArgsConstructor
public class ReservationService implements ReserveSeatUseCase {

    private final ReservationRepository repository;
    private final SeatGuardRepository guard;
    private final TransactionTemplate transactions;
    private final Clock clock;

    @Override
    public Reservation reserve(ReserveSeatCommand command) {
        // 가드 상태가 다른 학원의 회차·좌석이나 미수강 회차의 존재를 드러내지 않게 먼저 확인한다.
        validate(command);
        SeatGuardLease lease = guard.acquire(command.academyId(), command.sessionId(), command.seatId());
        if (!lease.allowed()) {
            throw new ConflictException(ReservationErrorCode.SEAT_ALREADY_RESERVED);
        }
        try {
            return transactions.execute(ignored -> reserveInTransaction(command));
        } catch (DataIntegrityViolationException e) {
            if (repository.existsByUser(command.academyId(), command.sessionId(), command.userId())) {
                throw new ConflictException(ReservationErrorCode.ALREADY_RESERVED_SESSION);
            }
            if (repository.existsBySeat(command.academyId(), command.sessionId(), command.seatId())) {
                throw new ConflictException(ReservationErrorCode.SEAT_ALREADY_RESERVED);
            }
            if (e.getMessage() != null && (e.getMessage().contains("fk_reservation_seat_version")
                    || e.getMessage().contains("fk_reservation_session_version"))) {
                throw new ConflictException(ReservationErrorCode.LAYOUT_CHANGED);
            }
            throw e;
        } finally {
            guard.release(command.academyId(), command.sessionId(), command.seatId(), lease);
        }
    }

    private Reservation reserveInTransaction(ReserveSeatCommand command) {
        CheckedSeat checked = validate(command);
        ReservationSession session = checked.session();
        ReservationSeat seat = checked.seat();
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        if (repository.existsByUser(command.academyId(), session.id(), command.userId())) {
            throw new ConflictException(ReservationErrorCode.ALREADY_RESERVED_SESSION);
        }
        if (repository.existsBySeat(command.academyId(), session.id(), seat.id())) {
            throw new ConflictException(ReservationErrorCode.SEAT_ALREADY_RESERVED);
        }
        return repository.save(new Reservation(null, command.academyId(), session.id(), command.userId(),
                session.templateVersionId(), seat.id(), seat.seatNumber(), now));
    }

    private CheckedSeat validate(ReserveSeatCommand command) {
        ReservationSession session = repository.findSession(command.academyId(), command.sessionId())
                .orElseThrow(() -> new NotFoundException(ReservationErrorCode.SESSION_NOT_FOUND));
        if (!repository.isEnrolled(command.academyId(), command.userId(), session.courseId())) {
            throw new NotFoundException(ReservationErrorCode.SESSION_NOT_FOUND);
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        if (now.isBefore(session.reservationOpenAt())) {
            throw new ValidationException(ReservationErrorCode.RESERVATION_NOT_OPEN,
                    "예약은 " + session.reservationOpenAt() + "에 열립니다", Map.of());
        }
        if (!now.isBefore(session.reservationCloseAt())) {
            throw new ValidationException(ReservationErrorCode.RESERVATION_CLOSED);
        }
        ReservationSeat seat = repository.findSeat(command.academyId(), session.templateVersionId(), command.seatId())
                .orElseGet(() -> {
                    if (!repository.isSeatOwnedByAcademy(command.academyId(), command.seatId())) {
                        throw new NotFoundException(ReservationErrorCode.SESSION_NOT_FOUND);
                    }
                    throw new ConflictException(ReservationErrorCode.LAYOUT_CHANGED);
                });
        if (repository.isBlocked(command.academyId(), session.id(), seat.id())) {
            throw new ValidationException(ReservationErrorCode.SEAT_BLOCKED);
        }
        return new CheckedSeat(session, seat);
    }

    private record CheckedSeat(ReservationSession session, ReservationSeat seat) {
    }
}
