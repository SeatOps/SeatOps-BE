package deachanPJ.deachan.domain.course.domain.repository;

import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface InstructorRepository {

    /** 이름 수정·삭제가 서로 겹치지 않게 강사 행을 쓰기 잠금으로 읽는다. 잠금 조회는 가장 최근 커밋을 본다. */
    Optional<Instructor> findByIdForUpdate(Long academyId, Long instructorId);

    /** 이름순. 수업명 수는 삭제되지 않은 수업명만 센다. */
    List<InstructorSummary> findSummaries(Long academyId);

    /** 이 강사를 쓰는 삭제되지 않은 수업명 수 */
    long countActiveCourses(Long academyId, Long instructorId);

    /** 새 강사면 등록, id가 있으면 이름을 바꾼다. 이름 중복은 DB 제약이 판단하고 409 INSTRUCTOR_NAME_DUPLICATED로 바꾼다 */
    Instructor save(Instructor instructor);

    void delete(Long academyId, Long instructorId, LocalDateTime deletedAt);
}
