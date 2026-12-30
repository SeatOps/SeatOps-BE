package deachanPJ.deachan.domain.course.presentation.api.response;

import deachanPJ.deachan.domain.course.domain.model.Instructor;

public record InstructorResponse(Long instructorId, String name) {

    public static InstructorResponse from(Instructor instructor) {
        return new InstructorResponse(instructor.id(), instructor.name());
    }
}
