package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.global.audit.BaseCreatedEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 좌석 템플릿의 버전 관리 엔티티 */
@Entity
@Getter
@Table(name = "template_version")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TemplateVersionJpaEntity extends BaseCreatedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "template_version_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "seat_template_id", nullable = false, updatable = false)
    private Long seatTemplateId;

    @Column(name = "version_no", nullable = false, updatable = false)
    private int versionNo;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "layout_json", nullable = false, updatable = false)
    private String layoutJson;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "content_hash", nullable = false, updatable = false, length = 64)
    private String contentHash;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "row_count", nullable = false, updatable = false)
    private int rowCount;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "col_count", nullable = false, updatable = false)
    private int colCount;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "seat_count", nullable = false, updatable = false)
    private int seatCount;

    @Builder
    private TemplateVersionJpaEntity(Long academyId, Long seatTemplateId, int versionNo, String layoutJson,
                                     String contentHash, int rowCount, int colCount, int seatCount) {

        this.academyId = academyId;
        this.seatTemplateId = seatTemplateId;
        this.versionNo = versionNo;
        this.layoutJson = layoutJson;
        this.contentHash = contentHash;
        this.rowCount = rowCount;
        this.colCount = colCount;
        this.seatCount = seatCount;
    }
}
