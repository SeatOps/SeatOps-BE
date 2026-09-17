package deachanPJ.deachan.domain.classroom.dto.response.lecture;

import deachanPJ.deachan.domain.classroom.entity.Lecture;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record LectureDetailResponse(
        Long lectureId,
        String message,
        Long classroomId,
        String classroomName,
        Long instructorId,
        String instructorName,
        Long subjectId,
        String subjectName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        LocalDateTime reservationOpenAt,
        LocalDateTime reservationCloseAt,
        int totalSeats,       // 총 좌석
        long reservedSeats,   // 예약된 좌석
        long availableSeats,   // 남은 좌석
        boolean isReserved, // [추가] 내가 예약했는지 여부
        String reservationStatus, // 예약 가능 상태 (OPEN, NOT_OPEN_YET, CLOSED)
        // 강의 종료 여부 (true면 종료됨)
        boolean isFinished
) {

    public static LectureDetailResponse from(
            Lecture lecture, String message, long reservedSeats,
            long blockedSeats, boolean isReserved) {

        // 상태 계산 로직
        LocalDateTime now = LocalDateTime.now();
        String status;

        if (now.isBefore(lecture.getReservationOpenAt())) {
            status = "NOT_OPEN_YET";
        } else if (now.isAfter(lecture.getReservationCloseAt())) {
            status = "CLOSED";
        } else {
            status = "OPEN";
        }

        // 종료 상태 파악하기
        boolean finished = now.isAfter(lecture.getEndTime());

        int totalSeats = lecture.getClassroom().getTotalSeat();

        return LectureDetailResponse.builder()
                .lectureId(lecture.getId())
                .message(message)
                .classroomId(lecture.getClassroom().getId())
                .classroomName(lecture.getClassroom().getName())
                .instructorId(lecture.getInstructor().getId())
                .instructorName(lecture.getInstructor().getName())
                .subjectId(lecture.getSubject().getId())
                .subjectName(lecture.getSubject().getName())
                .startTime(lecture.getStartTime())
                .endTime(lecture.getEndTime())
                .reservationOpenAt(lecture.getReservationOpenAt())
                .reservationCloseAt(lecture.getReservationCloseAt())
                .totalSeats(totalSeats)
                .reservedSeats(reservedSeats)
                .availableSeats(totalSeats - reservedSeats - blockedSeats)
                .isReserved(isReserved)
                .reservationStatus(status)
                .isFinished(finished)
                .build();
    }
}
