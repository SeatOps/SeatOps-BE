package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SpringDataSeatRepository extends JpaRepository<SeatJpaEntity, Long> {

    List<SeatJpaEntity> findByAcademyIdAndTemplateVersion_IdOrderByRowIdxAscColIdxAsc(
            Long academyId, Long templateVersionId);
}
