package deachanPJ.deachan.domain.reservation.infrastructure.persistence;

import deachanPJ.deachan.domain.reservation.domain.model.RepeatType;
import deachanPJ.deachan.global.audit.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.UUID;

/** 반복 묶음 집계. 회차는 이 집계의 ID만 참조한다. */
@Getter
@Entity
@Table(name = "repeat_group")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RepeatGroupJpaEntity extends BaseTimeEntity {

    @Id
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "repeat_group_id", nullable = false, columnDefinition = "binary(16)")
    private UUID id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "repeat_type", nullable = false, length = 10)
    private RepeatType repeatType;

    @Column(name = "repeat_until", nullable = false)
    private LocalDate repeatUntil;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;
}
