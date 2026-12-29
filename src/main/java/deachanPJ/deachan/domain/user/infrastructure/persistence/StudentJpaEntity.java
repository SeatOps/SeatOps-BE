package deachanPJ.deachan.domain.user.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "student")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudentJpaEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private UserJpaEntity user;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "attendance_number", nullable = false, length = 4)
    private String attendanceNumber;

    @Column(name = "student_phone", nullable = false, length = 20)
    private String studentPhone;

    @Column(name = "parent_phone", nullable = false, length = 20)
    private String parentPhone;

    @Builder
    private StudentJpaEntity(UserJpaEntity user, Long academyId, String attendanceNumber,
                             String studentPhone, String parentPhone) {
        this.user = user;
        this.academyId = academyId;
        this.attendanceNumber = attendanceNumber;
        this.studentPhone = studentPhone;
        this.parentPhone = parentPhone;
    }
}
