package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.model.SuspendedReason;
import deachanPJ.deachan.domain.user.domain.model.UserStatus;
import deachanPJ.deachan.global.security.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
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
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@Entity
@Table(name = "users")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserJpaEntity {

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

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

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
