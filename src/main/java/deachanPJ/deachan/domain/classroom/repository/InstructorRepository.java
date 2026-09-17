package deachanPJ.deachan.domain.classroom.repository;

import deachanPJ.deachan.domain.classroom.entity.Instructor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstructorRepository extends JpaRepository<Instructor,Long> {

    // [추가] 이름으로 강사 존재 여부 확인
    boolean existsByName(String name);

}
