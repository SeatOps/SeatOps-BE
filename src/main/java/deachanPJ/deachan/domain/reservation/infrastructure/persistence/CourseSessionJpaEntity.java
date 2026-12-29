package deachanPJ.deachan.domain.reservation.infrastructure.persistence;

import deachanPJ.deachan.global.audit.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/** 회차 집계의 루트. 수업·강의실·템플릿 버전·반복 묶음은 ID로 참조한다. */
@Getter
@Entity
@Table(name = "course_session")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseSessionJpaEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "course_session_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "course_id", nullable = false, updatable = false)
    private Long courseId;

    @Column(name = "classroom_id", nullable = false)
    private Long classroomId;

    @Column(name = "template_version_id", nullable = false)
    private Long templateVersionId;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "repeat_group_id", columnDefinition = "binary(16)")
    private UUID repeatGroupId;

    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private LocalDateTime endsAt;

    @Column(name = "reservation_open_at", nullable = false)
    private LocalDateTime reservationOpenAt;

    @Column(name = "reservation_close_at", nullable = false)
    private LocalDateTime reservationCloseAt;
}
