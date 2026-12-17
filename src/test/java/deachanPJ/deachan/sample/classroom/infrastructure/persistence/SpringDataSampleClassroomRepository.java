package deachanPJ.deachan.sample.classroom.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SpringDataSampleClassroomRepository extends JpaRepository<SampleClassroomJpaEntity, Long> {

    Optional<SampleClassroomJpaEntity> findByIdAndAcademyId(Long id, Long academyId);
}
