package deachanPJ.deachan.domain.classroom.domain.repository;

import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.ClassroomSummary;

import java.util.List;
import java.util.Optional;

/** 조회는 모두 삭제된 강의실 제외 */
public interface ClassroomRepository {

    boolean existsByName(Long academyId, String name);

    /** 같은 이름이 동시에 저장되면 CLASSROOM_NAME_DUPLICATED */
    Classroom save(Classroom classroom);

    Optional<Classroom> findById(Long academyId, Long classroomId);

    /** 이름순. 크기·좌석 수는 기본 템플릿의 최신 버전 값 */
    List<ClassroomSummary> findSummaries(Long academyId);
}
