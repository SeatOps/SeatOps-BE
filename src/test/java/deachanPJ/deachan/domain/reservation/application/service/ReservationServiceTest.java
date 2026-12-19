package deachanPJ.deachan.domain.reservation.application.service;

import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatCommand;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final ReserveSeatCommand COMMAND = new ReserveSeatCommand(7L, 72L, 300L, 5012L);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 19, 3, 0);

    @Mock ReservationRepository repository;
    @Mock SeatGuardRepository guard;

    ReservationService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        lenient().when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        service = new ReservationService(repository, guard, new TransactionTemplate(manager),
                Clock.fixed(Instant.parse("2026-12-18T18:00:00Z"), ZoneId.of("Asia/Seoul")));
    }

    @Test
    void reservesAndReleasesGuardAfterDatabaseWrite() {
        given(guard.acquire(7L, 300L, 5012L)).willReturn(SeatGuardLease.acquired("owner"));
        availableSession();
        given(repository.isEnrolled(7L, 72L, 30L)).willReturn(true);
        given(repository.findSeat(7L, 77L, 5012L)).willReturn(Optional.of(new ReservationSeat(5012L, "12")));
        given(repository.save(any())).willAnswer(call -> {
            Reservation candidate = call.getArgument(0);
            return new Reservation(9001L, candidate.academyId(), candidate.sessionId(), candidate.userId(),
                    candidate.templateVersionId(), candidate.seatId(), candidate.seatNumber(), candidate.reservedAt());
        });

        Reservation result = service.reserve(COMMAND);

        assertThat(result.id()).isEqualTo(9001L);
        assertThat(result.reservedAt()).isEqualTo(NOW);
        InOrder order = inOrder(guard, repository);
        order.verify(guard).acquire(7L, 300L, 5012L);
        order.verify(repository).save(any());
        order.verify(guard).release(7L, 300L, 5012L, SeatGuardLease.acquired("owner"));
    }

    @Test
    void busyGuardRejectsBeforeDatabaseWrite() {
        availableSession();
        given(repository.isEnrolled(7L, 72L, 30L)).willReturn(true);
        given(repository.findSeat(7L, 77L, 5012L)).willReturn(Optional.of(new ReservationSeat(5012L, "12")));
        given(guard.acquire(7L, 300L, 5012L)).willReturn(SeatGuardLease.busy());

        assertThatThrownBy(() -> service.reserve(COMMAND))
                .isInstanceOf(ConflictException.class)
                .satisfies(e -> assertThat(((ConflictException) e).getErrorCode())
                        .isEqualTo(ReservationErrorCode.SEAT_ALREADY_RESERVED));
        verify(repository, never()).save(any());
    }

    @Test
    void redisOutageFallsBackToDatabase() {
        given(guard.acquire(7L, 300L, 5012L)).willReturn(SeatGuardLease.unavailable());
        availableSession();
        given(repository.isEnrolled(7L, 72L, 30L)).willReturn(true);
        given(repository.findSeat(7L, 77L, 5012L)).willReturn(Optional.of(new ReservationSeat(5012L, "12")));
        given(repository.save(any())).willReturn(new Reservation(9001L, 7L, 300L, 72L, 77L, 5012L, "12", NOW));

        assertThat(service.reserve(COMMAND).id()).isEqualTo(9001L);
        verify(guard).release(7L, 300L, 5012L, SeatGuardLease.unavailable());
    }

    @Test
    void otherAcademyOrUnenrolledStudentCannotSeeSession() {
        availableSession();

        assertThatThrownBy(() -> service.reserve(COMMAND)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(guard);
    }

    @Test
    void closedSessionIsRejected() {
        given(repository.findSession(7L, 300L)).willReturn(Optional.of(
                new ReservationSession(300L, 7L, 30L, 77L, NOW.minusDays(1), NOW.minusSeconds(1))));
        given(repository.isEnrolled(7L, 72L, 30L)).willReturn(true);

        assertThatThrownBy(() -> service.reserve(COMMAND))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrorCode())
                        .isEqualTo(ReservationErrorCode.RESERVATION_CLOSED));
        verifyNoInteractions(guard);
    }

    private void availableSession() {
        given(repository.findSession(7L, 300L)).willReturn(Optional.of(
                new ReservationSession(300L, 7L, 30L, 77L, NOW.minusHours(1), NOW.plusHours(1))));
    }
}
