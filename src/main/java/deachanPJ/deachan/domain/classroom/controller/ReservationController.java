package deachanPJ.deachan.domain.classroom.controller;

import deachanPJ.deachan.domain.classroom.dto.request.ReservationUpdateRequest;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationResponse;
import deachanPJ.deachan.domain.classroom.dto.request.ReserveRequest;
import deachanPJ.deachan.domain.classroom.dto.response.reservation.ReservationUpdateResponse;
import deachanPJ.deachan.domain.classroom.dto.response.user.MyReservationCancelResponse;
import deachanPJ.deachan.domain.classroom.dto.response.user.MyReservationResponse;
import deachanPJ.deachan.domain.classroom.service.ReservationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    // 자리 예약
    @PostMapping
    public ResponseEntity<ReservationResponse> reserve(@RequestBody ReserveRequest request) {

        // SecurityContextHolder에서 현재 로그인한 사용자의 ID(username)를 꺼내서 사용
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Reservation] 예약 요청 - User: {}, LectureID: {}, Seat: {}",
                username, request.getLectureId(), request.getSeatNumber());

        ReservationResponse response = reservationService.reserveSeat(
                username,
                request.getLectureId(),
                request.getSeatNumber()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // 내 예약 조회
    @GetMapping("/myRV") // URL: GET /api/reservations/me
    public ResponseEntity<List<MyReservationResponse>> getMyReservations() {
        // 토큰에서 로그인한 사용자 ID 추출
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Reservation] 내 예약 목록 조회 - User: {}", username);

        List<MyReservationResponse> responses = reservationService.getMyReservations(username);

        return ResponseEntity.ok(responses);
    }

    // 내 예약 삭제
    @DeleteMapping("/myRV/{reservation_id}") // URL: DELETE /api/reservations/{reservationId}
    public ResponseEntity<MyReservationCancelResponse> cancelMyReservation(
            @PathVariable("reservation_id") Long reservationId
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Reservation] 예약 취소 요청 - User: {}, ReservationID: {}", username, reservationId);

        MyReservationCancelResponse response = reservationService.cancelMyReservation(username, reservationId);

        return ResponseEntity.ok(response);
    }

    // 내 예약 수정
    @PutMapping("/myRV/{reservation_id}") // URL: PUT /api/reservations/{reservation_id}
    public ResponseEntity<ReservationUpdateResponse> updateMyReservation(
            @PathVariable("reservation_id") Long reservationId,
            @RequestBody ReservationUpdateRequest request
    ) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();

        log.info("[Reservation] 예약 변경 요청 - User: {}, ReservationID: {}, NewSeat: {}",
                username, reservationId, request.seatNumber());

        ReservationUpdateResponse response = reservationService.updateMyReservationSeat(
                username,
                reservationId,
                request.seatNumber() // 변경할 좌석 번호
        );

        return ResponseEntity.ok(response);
    }
}
