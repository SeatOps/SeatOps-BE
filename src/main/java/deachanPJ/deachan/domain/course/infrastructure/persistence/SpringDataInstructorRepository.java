package deachanPJ.deachan.domain.course.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataInstructorRepository extends JpaRepository<InstructorJpaEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM InstructorJpaEntity i
            WHERE i.id = :instructorId AND i.academyId = :academyId AND i.deletedAt IS NULL
            """)
    Optional<InstructorJpaEntity> findActiveForUpdate(@Param("academyId") Long academyId,
                                                      @Param("instructorId") Long instructorId);

    @Query(value = """
            SELECT i.instructor_id AS instructorId,
                   i.name AS name,
                   COUNT(c.course_id) AS courseCount
            FROM instructor i
            LEFT JOIN course c
                   ON c.academy_id = i.academy_id
                  AND c.instructor_id = i.instructor_id
                  AND c.deleted_at IS NULL
            WHERE i.academy_id = :academyId
              AND i.deleted_at IS NULL
            GROUP BY i.instructor_id, i.name
            ORDER BY i.name, i.instructor_id
            """, nativeQuery = true)
    List<SummaryRow> findSummaries(@Param("academyId") Long academyId);

    @Query(value = """
            SELECT COUNT(*) FROM course
            WHERE academy_id = :academyId AND instructor_id = :instructorId AND deleted_at IS NULL
            """, nativeQuery = true)
    long countActiveCourses(@Param("academyId") Long academyId, @Param("instructorId") Long instructorId);

    interface SummaryRow {
        Long getInstructorId();
        String getName();
        long getCourseCount();
    }
}
