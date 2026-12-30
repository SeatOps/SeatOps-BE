package deachanPJ.deachan.domain.course.presentation.api.response;

import deachanPJ.deachan.domain.course.domain.model.Subject;

public record SubjectResponse(Long subjectId, String name) {

    public static SubjectResponse from(Subject subject) {
        return new SubjectResponse(subject.id(), subject.name());
    }
}
