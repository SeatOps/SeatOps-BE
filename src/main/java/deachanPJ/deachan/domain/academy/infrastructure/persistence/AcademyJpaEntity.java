package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.global.audit.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "academy")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AcademyJpaEntity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "academy_id")
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "varchar(20)")
    private AcademyStatus status;

    @Column(name = "logo_key")
    private String logoKey;

    @Builder
    private AcademyJpaEntity(Long id, String name, AcademyStatus status, String logoKey) {
        this.id = id;
        this.name = name;
        this.status = status;
        this.logoKey = logoKey;
    }
}
