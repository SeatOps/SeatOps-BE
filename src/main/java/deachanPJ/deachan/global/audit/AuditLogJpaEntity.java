package deachanPJ.deachan.global.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 한 번 쓰면 고치지 않는 기록이다. */
@Getter
@Entity
@Table(name = "audit_log")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLogJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_log_id")
    private Long id;

    @Column(name = "academy_id")
    private Long academyId;

    @Column(name = "actor_user_id", nullable = false)
    private Long actorUserId;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "http_method", nullable = false)
    private String httpMethod;

    @Column(name = "api_path", nullable = false)
    private String apiPath;

    @Column(name = "target_type")
    private String targetType;

    @Column(name = "target_id")
    private String targetId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Builder
    private AuditLogJpaEntity(Long academyId, Long actorUserId, String action, String httpMethod, String apiPath,
                              String targetType, String targetId, LocalDateTime createdAt) {
        this.academyId = academyId;
        this.actorUserId = actorUserId;
        this.action = action;
        this.httpMethod = httpMethod;
        this.apiPath = apiPath;
        this.targetType = targetType;
        this.targetId = targetId;
        this.createdAt = createdAt;
    }
}
