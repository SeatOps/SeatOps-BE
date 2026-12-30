package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SpringDataTemplateVersionRepository extends JpaRepository<TemplateVersionJpaEntity, Long> {

    Optional<TemplateVersionJpaEntity> findByIdAndAcademyId(Long id, Long academyId);

    Optional<TemplateVersionJpaEntity> findFirstByAcademyIdAndSeatTemplateIdOrderByVersionNoDesc(
            Long academyId, Long seatTemplateId);
}
