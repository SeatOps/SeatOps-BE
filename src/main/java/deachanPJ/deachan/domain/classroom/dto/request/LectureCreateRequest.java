package deachanPJ.deachan.domain.classroom.dto.request;


import java.time.LocalDateTime;
import java.util.List;

public record LectureCreateRequest(
        Long classroomId,
        Long instructorId, // 선택한 강사의 ID
        Long subjectId,    // 선택한 과목의 ID
        LocalDateTime startTime,
        LocalDateTime endTime,
        LocalDateTime reservationOpenAt,
        LocalDateTime reservationCloseAt,
        List<String> blockedSeatNumbers // 등록 시 함께 막을 좌석 번호
) {

}
