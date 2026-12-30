package deachanPJ.deachan.domain.course.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SpringDataInstructorRepository extends JpaRepository<InstructorJpaEntity, Long> {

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

    interface SummaryRow {
        Long getInstructorId();
        String getName();
        long getCourseCount();
    }
}
