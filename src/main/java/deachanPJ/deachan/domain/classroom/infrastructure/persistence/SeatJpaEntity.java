package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 템플릿 버전에 속한 좌석 하나를 저장하는 엔티티, 번호나 각 좌석 위치를 가짐, 버전이랑 같이 만들어짐! */
@Getter
@Entity
@Table(name = "seat")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeatJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seat_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_version_id", nullable = false, updatable = false)
    private TemplateVersionJpaEntity templateVersion;

    @Column(name = "seat_number", nullable = false, updatable = false, length = 20)
    private String seatNumber;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "row_idx", nullable = false, updatable = false)
    private int rowIdx; // 1부터 가능, 0 들어가면 에러

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "col_idx", nullable = false, updatable = false)
    private int colIdx;

    @Builder
    private SeatJpaEntity(Long academyId, TemplateVersionJpaEntity templateVersion, String seatNumber,
                          int rowIdx, int colIdx) {
        this.academyId = academyId;
        this.templateVersion = templateVersion;
        this.seatNumber = seatNumber;
        this.rowIdx = rowIdx;
        this.colIdx = colIdx;
    }
}