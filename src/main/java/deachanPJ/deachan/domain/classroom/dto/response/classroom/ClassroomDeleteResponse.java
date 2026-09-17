package deachanPJ.deachan.domain.classroom.dto.response.classroom;

public record ClassroomDeleteResponse(
        Long classroomId,
        String message
) {
    public static ClassroomDeleteResponse of(Long id) {
        return new ClassroomDeleteResponse(id, "강의실과 좌석이 정상적으로 삭제되었습니다.");
    }
}
