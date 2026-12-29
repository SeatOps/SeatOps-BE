package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import deachanPJ.deachan.global.audit.BaseTimeEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;


@Getter
@Entity
@Table(name = "banner")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BannerJpaEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "banner_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "pc_image_key", nullable = false)
    private String pcImageKey;

    @Column(name = "mobile_image_key", nullable = false)
    private String mobileImageKey;

    @Column(name = "link_url", length = 500)
    private String linkUrl;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Builder
    private BannerJpaEntity(Long id, Long academyId, String pcImageKey, String mobileImageKey,
                            String linkUrl, int sortOrder) {
        this.id = id;
        this.academyId = academyId;
        this.pcImageKey = pcImageKey;
        this.mobileImageKey = mobileImageKey;
        this.linkUrl = linkUrl;
        this.sortOrder = sortOrder;
    }
}
