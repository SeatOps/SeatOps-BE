package deachanPJ.deachan.domain.course.domain.model;

/** 강사 목록 한 줄. courseCount는 이 강사가 맡은 삭제되지 않은 수업명 수. */
public record InstructorSummary(Long instructorId, String name, int courseCount) {
}
