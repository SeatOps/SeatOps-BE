package deachanPJ.deachan.domain.classroom.domain.model;

import java.time.LocalDateTime;

/** 강의실 목록 한 줄. 크기와 좌석 수는 기본 템플릿의 최신 버전 값 */
public record ClassroomSummary(
        Long classroomId,
        String name,
        int rows,
        int cols,
        int seatCount,
        int versionNo,
        LocalDateTime updatedAt
) {
}
