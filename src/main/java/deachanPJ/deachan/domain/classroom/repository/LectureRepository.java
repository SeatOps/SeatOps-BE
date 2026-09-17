package deachanPJ.deachan.domain.classroom.repository;

import deachanPJ.deachan.domain.classroom.entity.Lecture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface LectureRepository extends JpaRepository<Lecture, Long> {

    // 진행 중인 강의가 있는지 확인
    boolean existsByClassroomId(Long classroomId);

    List<Lecture> findBySubjectId(Long subjectId);
    List<Lecture> findByInstructorId(Long instructorId);

    // 종료 시간(EndTime)이 현재(now)보다 이후인 강의만 조회
    // 즉, 아직 끝나지 않은 강의(진행 중 포함)를 최신순으로 가져옵니다.
    List<Lecture> findAllByEndTimeAfterOrderByCreatedDateDesc(LocalDateTime now);
}
