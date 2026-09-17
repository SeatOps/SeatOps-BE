package deachanPJ.deachan.domain.classroom.dto.response.lecture;

public record LectureUpdateResponse(
        Long lectureId,
        String message
) {
    public static LectureUpdateResponse of(Long id) {
        return new LectureUpdateResponse(id, "강의 정보가 성공적으로 수정되었습니다.");
    }
}
