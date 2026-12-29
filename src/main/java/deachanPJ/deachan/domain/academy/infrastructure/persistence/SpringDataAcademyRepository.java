package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import io.lettuce.core.dynamic.annotation.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface SpringDataAcademyRepository extends JpaRepository<AcademyJpaEntity, Long> {

    boolean existsByName(String name);

    @Query(value = """
            SELECT a.academy_id AS academyId,
                   a.name AS name,
                   a.status AS status,
                   a.created_at AS createdAt,
                   COUNT(u.user_id) AS adminCount
            FROM academy a
            LEFT JOIN users u ON u.academy_id = a.academy_id AND u.role = 'ACADEMY_ADMIN'
            GROUP BY a.academy_id
            ORDER BY CASE WHEN :sort = 'NAME' THEN a.name END,
                     a.created_at DESC,
                     a.academy_id DESC
            """, nativeQuery = true)
    List<SummaryRow> findSummaries(@Param("sort") String sort);

    interface SummaryRow {
        Long getAcademyId();
        String getName();
        String getStatus();
        LocalDateTime getCreatedAt();
        long getAdminCount();
    }
}