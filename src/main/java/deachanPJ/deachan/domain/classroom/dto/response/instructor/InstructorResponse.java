package deachanPJ.deachan.domain.classroom.dto.response.instructor;

import deachanPJ.deachan.domain.classroom.entity.Instructor;
import lombok.Builder;

@Builder
public record InstructorResponse(Long id,
                                 String name,
                                 String message) {

    public static InstructorResponse from(Instructor entity, String message) {
        return new InstructorResponse(
                entity.getId(),
                entity.getName(),
                message
        );
    }
}
