package deachanPJ.deachan.global.audit;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataAuditLogRepository extends JpaRepository<AuditLogJpaEntity, Long> {
}
