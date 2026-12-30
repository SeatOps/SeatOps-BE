package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SpringDataSeatTemplateRepository extends JpaRepository<SeatTemplateJpaEntity, Long> {

    @Query("""
            select t from SeatTemplateJpaEntity t
            where t.academyId = :academyId and t.classroomId = :classroomId
              and t.isDefault = true and t.deletedAt is null
            """)
    Optional<SeatTemplateJpaEntity> findDefault(
            @Param("academyId") Long academyId, @Param("classroomId") Long classroomId);
}
