package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.global.audit.SoftDeleteEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 강의실 엔티티 */
@Getter
@Entity
@Table(name = "classroom")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ClassroomJpaEntity extends SoftDeleteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "classroom_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "name", nullable = false, length = 50)
    private String name; // 강의실 이름

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    @Builder
    private ClassroomJpaEntity(Long academyId, String name) {
        this.academyId = academyId;
        this.name = name;
    }

}
