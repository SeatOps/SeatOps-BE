package deachanPJ.deachan.sample.classroom.application.usecase;

import deachanPJ.deachan.sample.classroom.domain.model.SampleClassroom;

public interface SampleClassroomUseCase {

    SampleClassroom get(Long academyId, Long classroomId);

    SampleClassroom create(Long academyId, String name);

    SampleClassroom rename(Long academyId, Long classroomId, String name);
}
