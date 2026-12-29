package deachanPJ.deachan.domain.course.infrastructure.persistence;

import deachanPJ.deachan.domain.course.domain.model.CourseGrade;
import deachanPJ.deachan.global.audit.SoftDeleteEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 수업 집계의 저장 모델. 과목과 강사는 별도 집계이므로 ID로 참조한다. */
@Getter
@Entity
@Table(name = "course")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseJpaEntity extends SoftDeleteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "course_id")
    private Long id;

    @Column(name = "academy_id", nullable = false, updatable = false)
    private Long academyId;

    @Column(name = "subject_id", nullable = false)
    private Long subjectId;

    @Column(name = "instructor_id", nullable = false)
    private Long instructorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "grade", nullable = false, length = 20)
    private CourseGrade grade;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "join_code", columnDefinition = "char(8)")
    private String joinCode;
}
