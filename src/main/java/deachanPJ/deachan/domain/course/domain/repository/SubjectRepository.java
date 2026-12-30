package deachanPJ.deachan.domain.course.domain.repository;

import deachanPJ.deachan.domain.course.domain.model.Subject;
import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 과목 저장소. 삭제된 과목은 없는 것으로 본다. */
public interface SubjectRepository {

    Optional<Subject> findById(Long academyId, Long subjectId);

    /** 삭제와 수업명 등록이 겹치지 않게 과목 행을 쓰기 잠금으로 읽는다. */
    Optional<Subject> findByIdForUpdate(Long academyId, Long subjectId);

    /** 이름순. 수업명 수는 삭제되지 않은 수업명만 센다. */
    List<SubjectSummary> findSummaries(Long academyId);

    long countActiveCourses(Long academyId, Long subjectId);

    /** 새 과목이면 등록, id가 있으면 이름을 바꾼다. 이름 중복은 DB 제약이 판단하고 409 SUBJECT_NAME_DUPLICATED로 바꾼다 */
    Subject save(Subject subject);

    void delete(Long academyId, Long subjectId, LocalDateTime deletedAt);
}
