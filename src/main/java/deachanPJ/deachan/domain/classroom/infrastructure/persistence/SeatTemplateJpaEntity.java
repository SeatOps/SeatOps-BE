package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.global.audit.SoftDeleteEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 강의실의 좌석 템플릿 */
@Getter
@Entity
@Table(name = "seat_template")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeatTemplateJpaEntity extends SoftDeleteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "seat_template_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "classroom_id", nullable = false, updatable = false)
    private Long classroomId;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Builder
    private SeatTemplateJpaEntity(Long academyId, Long classroomId, String name, boolean isDefault) {
        this.academyId = academyId;
        this.classroomId = classroomId;
        this.name = name;
        this.isDefault = isDefault;
    }
}