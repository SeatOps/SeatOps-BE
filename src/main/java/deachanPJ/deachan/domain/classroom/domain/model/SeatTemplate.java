package deachanPJ.deachan.domain.classroom.domain.model;

import java.time.LocalDateTime;

/** 강의실의 좌석 템플릿. 1차에는 강의실마다 기본 템플릿 하나 */
public record SeatTemplate(
        Long id,
        Long academyId,
        Long classroomId,
        String name,
        boolean isDefault,
        Long lockVersion,
        LocalDateTime updatedAt
) {

    public static SeatTemplate defaultOf(Long academyId, Long classroomId, String name) {
        return new SeatTemplate(null, academyId, classroomId, name, true, null, null);
    }
}
