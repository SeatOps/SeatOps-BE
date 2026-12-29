package deachanPJ.deachan.domain.reservation.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 예약 집계의 저장 모델. 회차·학생·좌석은 각각 ID로 참조한다. */
@Getter
@Entity
@Table(name = "reservation")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReservationJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reservation_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "course_session_id", nullable = false, updatable = false)
    private Long courseSessionId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "template_version_id", nullable = false, updatable = false)
    private Long templateVersionId;

    @Column(name = "seat_id", nullable = false)
    private Long seatId;

    @Column(name = "reserved_at", nullable = false, updatable = false)
    private LocalDateTime reservedAt;
}
