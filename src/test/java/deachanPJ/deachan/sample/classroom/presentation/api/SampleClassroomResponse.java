package deachanPJ.deachan.sample.classroom.presentation.api;

import deachanPJ.deachan.sample.classroom.domain.model.SampleClassroom;

public record SampleClassroomResponse(Long id, String name) {

    static SampleClassroomResponse from(SampleClassroom classroom) {
        return new SampleClassroomResponse(classroom.id(), classroom.name());
    }
}
