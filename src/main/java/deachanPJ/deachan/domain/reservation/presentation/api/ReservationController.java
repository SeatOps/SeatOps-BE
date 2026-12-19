package deachanPJ.deachan.domain.reservation.presentation.api;

import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatCommand;
import deachanPJ.deachan.domain.reservation.application.usecase.ReserveSeatUseCase;
import deachanPJ.deachan.domain.reservation.presentation.api.request.ReserveSeatRequest;
import deachanPJ.deachan.domain.reservation.presentation.api.response.ReservationResponse;
import deachanPJ.deachan.global.audit.Audited;
import deachanPJ.deachan.global.security.CurrentUser;
import deachanPJ.deachan.global.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ReservationController {

    private final ReserveSeatUseCase reserveSeatUseCase;

    @PostMapping("/api/me/reservations")
    @PreAuthorize("hasRole('STUDENT')")
    @Audited(action = "RESERVATION_CREATE", targetType = "RESERVATION", target = "#result.reservationId")
    public ResponseEntity<ReservationResponse> reserve(
            @CurrentUser LoginUser user, @Valid @RequestBody ReserveSeatRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ReservationResponse.from(
                reserveSeatUseCase.reserve(new ReserveSeatCommand(
                        user.academyId(), user.userId(), request.sessionId(), request.seatId()))));
    }
}
