package deachanPJ.deachan.domain.classroom.dto.response.subject;

import deachanPJ.deachan.domain.classroom.entity.Subject;

public record SubjectResponse(
        Long id,
        String name,
        String message) {
    public static SubjectResponse from(Subject entity, String message) {
        return new SubjectResponse(
                entity.getId(),
                entity.getName(),
                message
        );
    }
}
