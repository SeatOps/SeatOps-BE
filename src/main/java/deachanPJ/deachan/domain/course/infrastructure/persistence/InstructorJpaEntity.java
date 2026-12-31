package deachanPJ.deachan.domain.course.infrastructure.persistence;

import deachanPJ.deachan.global.audit.SoftDeleteEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 강사 집계의 저장 모델. 로그인 계정과 별개다. */
@Getter
@Entity
@Table(name = "instructor")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InstructorJpaEntity extends SoftDeleteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "instructor_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "name", nullable = false, length = 30)
    private String name;

    public static InstructorJpaEntity create(Long academyId, String name) {
        InstructorJpaEntity entity = new InstructorJpaEntity();
        entity.academyId = academyId;
        entity.name = name;
        return entity;
    }

    public void rename(String name) {
        this.name = name;
    }
}
