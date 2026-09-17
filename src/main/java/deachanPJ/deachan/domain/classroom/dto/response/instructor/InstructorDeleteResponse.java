package deachanPJ.deachan.domain.classroom.dto.response.instructor;


public record InstructorDeleteResponse(
        Long instructorId,
        String message
) {
    public static InstructorDeleteResponse of(Long id, String message) {
        return new InstructorDeleteResponse(id, message);
    }
}
