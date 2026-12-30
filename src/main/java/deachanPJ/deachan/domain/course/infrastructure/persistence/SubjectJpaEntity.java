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

/** 과목 집계의 저장 모델. 수업에서는 과목 ID만 참조한다. */
@Getter
@Entity
@Table(name = "subject")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubjectJpaEntity extends SoftDeleteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subject_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "name", nullable = false, length = 30)
    private String name;

    public static SubjectJpaEntity create(Long academyId, String name) {
        SubjectJpaEntity entity = new SubjectJpaEntity();
        entity.academyId = academyId;
        entity.name = name;
        return entity;
    }

    public void rename(String name) {
        this.name = name;
    }
}
