package deachanPJ.deachan.domain.course.domain.model;

/** 강사. 수업명(Course)을 맡는 사람 이름이며 로그인 계정과 별개다. 학원 안에서 이름이 겹치지 않는다. */
public record Instructor(Long id, Long academyId, String name) {

    public static Instructor create(Long academyId, String name) {
        return new Instructor(null, academyId, name);
    }

    public boolean hasName(String other) {
        return name.equals(other);
    }
}
