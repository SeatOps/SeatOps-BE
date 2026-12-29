package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.model.SuspendedReason;
import deachanPJ.deachan.domain.user.domain.model.UserStatus;
import deachanPJ.deachan.global.audit.BaseTimeEntity;
import deachanPJ.deachan.global.security.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserJpaEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(name = "academy_id", updatable = false)
    private Long academyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, columnDefinition = "varchar(20)")
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "varchar(20)")
    private UserStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "suspended_reason", columnDefinition = "varchar(20)")
    private SuspendedReason suspendedReason;

    @Column(name = "username", nullable = false)
    private String username;

    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "email", nullable = false)
    private String email;

    /** 빌더에 없다. 가입 기능에서 도메인 User에도 넣어야 save 때 지워지지 않는다. */
    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Builder
    private UserJpaEntity(Long id, Long academyId, Role role, UserStatus status, SuspendedReason suspendedReason,
                          String username, String password, String name, String email) {
        this.id = id;
        this.academyId = academyId;
        this.role = role;
        this.status = status;
        this.suspendedReason = suspendedReason;
        this.username = username;
        this.password = password;
        this.name = name;
        this.email = email;
    }
}
