package deachanPJ.deachan.domain.classroom.dto.response.seat;

import deachanPJ.deachan.domain.classroom.entity.Lecture;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record LectureWithSeatResponse(
        // 1. 강의 기본 정보
        Long lectureId,
        String lectureName,      // 과목명
        String instructorName,   // 강사명
        String classroomName,    // 강의실명 (예: 601호)
        LocalDateTime startTime, // 수업 시작 시간
        LocalDateTime endTime,   // 수업 종료 시간

        // 2. 좌석 리스트 (여기에 seatId, status 등이 다 들어있음)
        List<SeatStatusResponse> seats
) {
    public static LectureWithSeatResponse of(Lecture lecture, List<SeatStatusResponse> seats) {
        return LectureWithSeatResponse.builder()
                .lectureId(lecture.getId())
                .lectureName(lecture.getSubject().getName())
                .instructorName(lecture.getInstructor().getName())
                .classroomName(lecture.getClassroom().getName())
                .startTime(lecture.getStartTime())
                .endTime(lecture.getEndTime())
                .seats(seats)
                .build();
    }
}
