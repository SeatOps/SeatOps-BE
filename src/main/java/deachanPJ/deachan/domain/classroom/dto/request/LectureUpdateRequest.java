package deachanPJ.deachan.domain.classroom.dto.request;

import java.time.LocalDateTime;
import java.util.List;

public record LectureUpdateRequest(
        Long classroomId,
        Long instructorId,
        Long subjectId,
        LocalDateTime startTime,
        LocalDateTime endTime,
        LocalDateTime reservationOpenAt,
        LocalDateTime reservationCloseAt,
        List<String> blockedSeatNumbers // 두 번째 페이지에서 막을 좌석들 선태
) {
}
