package deachanPJ.deachan.domain.classroom.dto.response.reservation;

import deachanPJ.deachan.domain.classroom.entity.Reservation;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record ReservationUpdateResponse(
        Long reservationId,
        Long lectureId, // 강의 id
        String attendanceNumber, // 출결 번호
        String parentPhoneNumber, // 부모님 번호
        String nickname,
        String updatedSeatNumber,
        LocalDateTime updatedAt,
        String message
) {
    public static ReservationUpdateResponse from(Reservation r, String message) {
        return ReservationUpdateResponse.builder()
                .reservationId(r.getId())
                .lectureId(r.getLecture().getId())
                .attendanceNumber(r.getUser().getAttendanceNumber())
                .parentPhoneNumber(r.getUser().getParentPhoneNumber())
                .nickname(r.getUser().getNickname())
                .updatedSeatNumber(r.getSeat().getSeatNumber()) // 바뀐 좌석 번호
                // UserEntity나 Reservation에 updatedDate가 있다면 그걸 쓰고, 없으면 현재 시간
                .updatedAt(LocalDateTime.now())
                .message(message)
                .build();
    }
}
