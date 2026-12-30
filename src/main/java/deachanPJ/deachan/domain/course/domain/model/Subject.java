package deachanPJ.deachan.domain.course.domain.model;

/** 과목. 수업명(Course)의 위 단계로, 학원 안에서 이름이 겹치지 않는다. */
public record Subject(Long id, Long academyId, String name) {

    public static Subject create(Long academyId, String name) {
        return new Subject(null, academyId, name);
    }

    public boolean hasName(String other) {
        return name.equals(other);
    }
}
