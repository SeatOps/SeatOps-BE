package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.global.audit.BaseCreatedEntity;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** 초대 대기 중인 관리자. 수락하면 users 행을 만들고 usedAt을 채운다. */
@Getter
@Entity
@Table(name = "admin_invitation")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminInvitationJpaEntity extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "admin_invitation_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "name", nullable = false, length = 50)
    private String name;

    @Column(name = "username", nullable = false, length = 30)
    private String username;

    @Column(name = "email", nullable = false, length = 100)
    private String email;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "token_hash", nullable = false, length = 32)
    private byte[] tokenHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Builder
    private AdminInvitationJpaEntity(Long academyId, String name, String username, String email,
                                     byte[] tokenHash, LocalDateTime expiresAt) {
        this.academyId = academyId;
        this.name = name;
        this.username = username;
        this.email = email;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }
}
