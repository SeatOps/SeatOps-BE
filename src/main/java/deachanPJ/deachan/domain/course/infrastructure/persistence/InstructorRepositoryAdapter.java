package deachanPJ.deachan.domain.course.infrastructure.persistence;

import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.domain.course.domain.repository.InstructorRepository;
import deachanPJ.deachan.global.error.ConflictException;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
@RequiredArgsConstructor
public class InstructorRepositoryAdapter implements InstructorRepository {

    private static final String NAME_UNIQUE = "uk_instructor_name_active";

    private final SpringDataInstructorRepository springDataInstructorRepository;
    private final InstructorPersistenceMapper instructorPersistenceMapper;

    @Override
    public List<InstructorSummary> findSummaries(Long academyId) {
        return springDataInstructorRepository.findSummaries(academyId).stream()
                .map(row -> new InstructorSummary(row.getInstructorId(), row.getName(), (int) row.getCourseCount()))
                .toList();
    }

    @Override
    public Instructor save(Instructor instructor) {
        InstructorJpaEntity entity = InstructorJpaEntity.create(instructor.academyId(), instructor.name());
        try {
            return instructorPersistenceMapper.toDomain(springDataInstructorRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (violates(e, NAME_UNIQUE)) {
                throw new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED);
            }
            throw e;
        }
    }

    /** MySQL은 제약 이름을 "instructor.uk_instructor_name_active"처럼 테이블 이름을 붙여 준다. */
    private static boolean violates(DataIntegrityViolationException e, String constraint) {
        return e.getCause() instanceof ConstraintViolationException cause
                && cause.getConstraintName() != null
                && cause.getConstraintName().endsWith(constraint);
    }
}
