package deachanPJ.deachan.domain.reservation.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회차 집계 안의 차단 좌석. 좌석 자체는 Classroom 컨텍스트의 ID로 참조한다. */
@Getter
@Entity
@Table(name = "blocked_seat")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BlockedSeatJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "blocked_seat_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_session_id", nullable = false, updatable = false)
    private CourseSessionJpaEntity courseSession;

    @Column(name = "template_version_id", nullable = false, updatable = false)
    private Long templateVersionId;

    @Column(name = "seat_id", nullable = false, updatable = false)
    private Long seatId;
}
