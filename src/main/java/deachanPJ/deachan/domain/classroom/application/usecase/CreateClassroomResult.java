package deachanPJ.deachan.domain.classroom.application.usecase;

public record CreateClassroomResult(Long classroomId, Long templateId, int versionNo, int seatCount) {
}
