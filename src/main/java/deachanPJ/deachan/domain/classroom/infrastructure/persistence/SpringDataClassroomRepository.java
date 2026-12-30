package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SpringDataClassroomRepository extends JpaRepository<ClassroomJpaEntity, Long> {

    boolean existsByAcademyIdAndNameAndDeletedAtIsNull(Long academyId, String name);

    Optional<ClassroomJpaEntity> findByIdAndAcademyIdAndDeletedAtIsNull(Long id, Long academyId);

    /** 강의실마다 기본 템플릿의 최신 버전 하나만 붙여 한 번에 조회 */
    @Query("""
            select c.id as classroomId, c.name as name, v.rowCount as rowCount, v.colCount as colCount,
                   v.seatCount as seatCount, v.versionNo as versionNo, t.updatedAt as updatedAt
            from ClassroomJpaEntity c
            join SeatTemplateJpaEntity t on t.classroomId = c.id and t.academyId = c.academyId
                 and t.isDefault = true and t.deletedAt is null
            join TemplateVersionJpaEntity v on v.seatTemplateId = t.id and v.academyId = t.academyId
            where c.academyId = :academyId and c.deletedAt is null
              and v.versionNo = (select max(v2.versionNo) from TemplateVersionJpaEntity v2
                                 where v2.seatTemplateId = t.id and v2.academyId = t.academyId)
            order by c.name, c.id
            """)
    List<SummaryRow> findSummaries(@Param("academyId") Long academyId);

    interface SummaryRow {
        Long getClassroomId();
        String getName();
        int getRowCount();
        int getColCount();
        int getSeatCount();
        int getVersionNo();
        LocalDateTime getUpdatedAt();
    }
}
