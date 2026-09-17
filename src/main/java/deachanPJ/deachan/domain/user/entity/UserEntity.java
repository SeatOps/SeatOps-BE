package deachanPJ.deachan.domain.user.entity;

import deachanPJ.deachan.domain.user.dto.request.UserRequestDTO;
import deachanPJ.deachan.domain.user.entity.enums.SocialProviderType;
import deachanPJ.deachan.domain.user.entity.enums.UserRoleType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "user")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", unique = true)
    private String username; // id

    @Column(name = "password")
    private String password; // password

    @Column(name = "is_lock", nullable = false)
    private Boolean isLock = false;

    @Column(name = "is_social", nullable = false)
    private Boolean isSocial = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "social_provider_type")
    private SocialProviderType socialProviderType;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_type", nullable = false)
    private UserRoleType roleType; // admin / user

    @Column(name = "nickname")
    private String nickname;

    @Column(name = "attendance_number", unique = true, length = 4)
    private String attendanceNumber;

    @Column(name = "parent_phone_number", length = 20)
    private String parentPhoneNumber;

    @CreatedDate
    @Column(name = "created_date")
    private LocalDateTime createdDate;

    @LastModifiedDate
    @Column(name = "updated_date")
    private LocalDateTime updatedDate;

    @Column(name = "is_approved", nullable = false)
    private Boolean isApproved = false;

    // 기존 재원생 가입 완료 처리 (아이디, 비번 설정)
    public void updateAccountInfo(String username, String encodedPassword) {
        this.username = username;
        this.password = encodedPassword;
        this.createdDate = LocalDateTime.now();
    }

    public void updateUser(UserRequestDTO dto) {
        if (dto.getNickname() != null && !dto.getNickname().isBlank()) {
            this.nickname = dto.getNickname();
        }
        if (dto.getAttendanceNumber() != null && !dto.getAttendanceNumber().isBlank()) {
            this.attendanceNumber = dto.getAttendanceNumber();
        }
        if (dto.getParentPhoneNumber() != null && !dto.getParentPhoneNumber().isBlank()) {
            this.parentPhoneNumber = dto.getParentPhoneNumber();
        }
    }

    // 소셜 가입 시 필수 정보를 저장하는 메서드
    public void completeInfo(String nickname, String attendanceNumber, String parentPhoneNumber) {
        this.nickname = nickname;
        this.attendanceNumber = attendanceNumber;
        this.parentPhoneNumber = parentPhoneNumber;
    }

    public void updatePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void approve() {
        this.isApproved = true;
    }

    // Role GUEST를 User로 권한 승급 시켜주는 메서드
    public void upgradeToUser() {
        this.roleType = UserRoleType.USER;
    }
}
