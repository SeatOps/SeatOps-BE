package deachanPJ.deachan.domain.classroom.dto.response.lecture;

public record LectureDeleteResponse(
        Long lectureId,
        String message
) {
    public static LectureDeleteResponse of(Long id) {
        return new LectureDeleteResponse(id, "예약 반과 예약 내역이 모두 삭제되었습니다.");
    }
}
