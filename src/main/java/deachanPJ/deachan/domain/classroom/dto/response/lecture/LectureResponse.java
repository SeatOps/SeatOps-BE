package deachanPJ.deachan.domain.classroom.dto.response.lecture;

import deachanPJ.deachan.domain.classroom.entity.Lecture;

import java.util.List;

public record LectureResponse(
        Long lectureId, // 강의 id
        List<String> blockedSeatNumbers, // 막히 좌석 리스트
        String message
) {
    public static LectureResponse from(Lecture lecture, List<String> blockedSeatNumbers, String message) {
        return new LectureResponse(
                lecture.getId(),
                blockedSeatNumbers,
                message
        );
    }
}
