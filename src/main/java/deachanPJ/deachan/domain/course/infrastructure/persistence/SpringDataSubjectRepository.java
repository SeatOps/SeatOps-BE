package deachanPJ.deachan.domain.course.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataSubjectRepository extends JpaRepository<SubjectJpaEntity, Long> {

    Optional<SubjectJpaEntity> findByIdAndAcademyIdAndDeletedAtIsNull(Long id, Long academyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s FROM SubjectJpaEntity s
            WHERE s.id = :subjectId AND s.academyId = :academyId AND s.deletedAt IS NULL
            """)
    Optional<SubjectJpaEntity> findActiveForUpdate(@Param("academyId") Long academyId,
                                                   @Param("subjectId") Long subjectId);

    @Query(value = """
            SELECT s.subject_id AS subjectId,
                   s.name AS name,
                   COUNT(c.course_id) AS courseCount
            FROM subject s
            LEFT JOIN course c
                   ON c.academy_id = s.academy_id
                  AND c.subject_id = s.subject_id
                  AND c.deleted_at IS NULL
            WHERE s.academy_id = :academyId
              AND s.deleted_at IS NULL
            GROUP BY s.subject_id, s.name
            ORDER BY s.name, s.subject_id
            """, nativeQuery = true)
    List<SummaryRow> findSummaries(@Param("academyId") Long academyId);

    @Query(value = """
            SELECT COUNT(*) FROM course
            WHERE academy_id = :academyId AND subject_id = :subjectId AND deleted_at IS NULL
            """, nativeQuery = true)
    long countActiveCourses(@Param("academyId") Long academyId, @Param("subjectId") Long subjectId);

    interface SummaryRow {
        Long getSubjectId();
        String getName();
        long getCourseCount();
    }
}
