package deachanPJ.deachan.domain.classroom.dto.response.user;

import deachanPJ.deachan.domain.classroom.entity.Reservation;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class MyReservationResponse {
    private Long reservationId;
    private Long lectureId;
    private String subjectName;      // 과목
    private String instructorName;   // 강사
    private String classroomName;    // 강의실
    private LocalDateTime startTime; // 수업 시작
    private LocalDateTime endTime;   // 수업 종료
    private LocalDateTime reservationOpenAt;  // 예약 시작
    private LocalDateTime reservationCloseAt; // 예약 마감
    private String mySeatNumber;     // 내가 예약한 자리
    private long totalSeats;         // 총 자리 수
    private long reservedSeats;      // 현재 예약된 자리 수

    public static MyReservationResponse from(Reservation reservation, long totalSeats, long reservedSeats) {
        return MyReservationResponse.builder()
                .reservationId(reservation.getId())
                .lectureId(reservation.getLecture().getId())
                .subjectName(reservation.getLecture().getSubject().getName())
                .instructorName(reservation.getLecture().getInstructor().getName()) // 또는 getName()
                .classroomName(reservation.getLecture().getClassroom().getName())
                .startTime(reservation.getLecture().getStartTime())
                .endTime(reservation.getLecture().getEndTime())
                .reservationOpenAt(reservation.getLecture().getReservationOpenAt())
                .reservationCloseAt(reservation.getLecture().getReservationCloseAt())
                .mySeatNumber(reservation.getSeat().getSeatNumber())
                .totalSeats(totalSeats)
                .reservedSeats(reservedSeats)
                .build();
    }
}
