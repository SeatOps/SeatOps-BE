package deachanPJ.deachan.domain.course.domain.repository;

import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;

import java.util.List;

public interface InstructorRepository {

    /** 이름순. 수업명 수는 삭제되지 않은 수업명만 센다. */
    List<InstructorSummary> findSummaries(Long academyId);

    /** 새 강사를 등록한다. 이름 중복은 DB 제약이 판단하고 409 INSTRUCTOR_NAME_DUPLICATED로 바꾼다 */
    Instructor save(Instructor instructor);
}
