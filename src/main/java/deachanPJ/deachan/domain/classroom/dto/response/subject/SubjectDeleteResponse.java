package deachanPJ.deachan.domain.classroom.dto.response.subject;

public record SubjectDeleteResponse(
        Long subjectId,
        String message
) {
    public static SubjectDeleteResponse of(Long id, String message) {
        return new SubjectDeleteResponse(id, message);
    }
}
