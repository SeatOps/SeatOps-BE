package deachanPJ.deachan.domain.classroom.dto.response.reservation;

import deachanPJ.deachan.domain.classroom.entity.Reservation;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record ReservationAdminResponse(
        Long reservationId,
        Long userId,
        Long seatId,
        String attendanceNumber, // 출결 번호
        String parentPhoneNumber, // 부모님 번호
        String nickname, // 실명
        String seatNumber, // 좌석 번호
        LocalDateTime reservedAt, // 예약 시간
        String message
) {
    public static ReservationAdminResponse from(Reservation r, String message) {
        return ReservationAdminResponse.builder()
                .reservationId(r.getId())
                .userId(r.getUser().getId())
                .seatId(r.getSeat().getId())
                .attendanceNumber(r.getUser().getAttendanceNumber())
                .parentPhoneNumber(r.getUser().getParentPhoneNumber())
                .nickname(r.getUser().getNickname())
                .seatNumber(r.getSeat().getSeatNumber())
                .reservedAt(r.getReservedAt())
                .message(message)
                .build();
    }
}
