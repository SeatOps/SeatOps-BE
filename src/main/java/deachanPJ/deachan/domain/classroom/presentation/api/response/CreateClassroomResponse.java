package deachanPJ.deachan.domain.classroom.presentation.api.response;

import deachanPJ.deachan.domain.classroom.application.usecase.CreateClassroomResult;

public record CreateClassroomResponse(Long classroomId, Long templateId, int versionNo, int seatCount) {

    public static CreateClassroomResponse from(CreateClassroomResult result) {
        return new CreateClassroomResponse(
                result.classroomId(), result.templateId(), result.versionNo(), result.seatCount());
    }
}
