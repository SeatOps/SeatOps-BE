package deachanPJ.deachan.domain.classroom.application.usecase;

import deachanPJ.deachan.domain.classroom.domain.model.ClassroomSummary;

import java.util.List;

public interface ClassroomUseCase {

    /** 강의실·기본 템플릿·버전 1·좌석을 함께 생성 */
    CreateClassroomResult create(CreateClassroomCommand command);

    List<ClassroomSummary> findAll(Long academyId);

    /** 없으면 CLASSROOM_NOT_FOUND */
    ClassroomDetail get(Long academyId, Long classroomId);
}
