package deachanPJ.deachan.domain.course.domain.model;

/** 과목 목록 한 줄. courseCount는 삭제되지 않은 수업명 수. */
public record SubjectSummary(Long subjectId, String name, int courseCount) {
}
