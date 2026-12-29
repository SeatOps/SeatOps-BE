package deachanPJ.deachan.sample.classroom.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "classroom")
@EntityListeners(AuditingEntityListener.class)
public class SampleClassroomJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "classroom_id")
    Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    Long academyId;

    @Column(name = "name", nullable = false)
    String name;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    LocalDateTime updatedAt;

    protected SampleClassroomJpaEntity() {
    }

    SampleClassroomJpaEntity(Long academyId, String name) {
        this.academyId = academyId;
        this.name = name;
    }
}
