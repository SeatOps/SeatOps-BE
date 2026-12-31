package deachanPJ.deachan.domain.course.infrastructure.persistence;

import deachanPJ.deachan.domain.course.domain.exception.InstructorErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Instructor;
import deachanPJ.deachan.domain.course.domain.model.InstructorSummary;
import deachanPJ.deachan.domain.course.domain.repository.InstructorRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class InstructorRepositoryAdapter implements InstructorRepository {

    private static final String NAME_UNIQUE = "uk_instructor_name_active";

    private final SpringDataInstructorRepository springDataInstructorRepository;
    private final InstructorPersistenceMapper instructorPersistenceMapper;

    @Override
    public Optional<Instructor> findByIdForUpdate(Long academyId, Long instructorId) {
        return springDataInstructorRepository.findActiveForUpdate(academyId, instructorId)
                .map(instructorPersistenceMapper::toDomain);
    }

    @Override
    public List<InstructorSummary> findSummaries(Long academyId) {
        return springDataInstructorRepository.findSummaries(academyId).stream()
                .map(row -> new InstructorSummary(row.getInstructorId(), row.getName(), (int) row.getCourseCount()))
                .toList();
    }

    @Override
    public long countActiveCourses(Long academyId, Long instructorId) {
        return springDataInstructorRepository.countActiveCourses(academyId, instructorId);
    }

    @Override
    public Instructor save(Instructor instructor) {
        InstructorJpaEntity entity = instructor.id() == null
                ? InstructorJpaEntity.create(instructor.academyId(), instructor.name())
                : renamed(instructor);
        try {
            return instructorPersistenceMapper.toDomain(springDataInstructorRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (violates(e, NAME_UNIQUE)) {
                throw new ConflictException(InstructorErrorCode.INSTRUCTOR_NAME_DUPLICATED);
            }
            throw e;
        }
    }

    @Override
    public void delete(Long academyId, Long instructorId, LocalDateTime deletedAt) {
        InstructorJpaEntity entity = getActive(academyId, instructorId);
        entity.delete(deletedAt);
        springDataInstructorRepository.saveAndFlush(entity);
    }

    private InstructorJpaEntity renamed(Instructor instructor) {
        InstructorJpaEntity entity = getActive(instructor.academyId(), instructor.id());
        entity.rename(instructor.name());
        return entity;
    }

    /**
     * 서비스가 같은 트랜잭션에서 이미 읽은 강사면 PK 조회가 1차 캐시에서 꺼내 SQL이 나가지 않는다.
     * PK로만 찾으므로 학원과 삭제 여부는 여기서 다시 확인한다(빼면 다른 학원 강사를 고칠 수 있다).
     */
    private InstructorJpaEntity getActive(Long academyId, Long instructorId) {
        return springDataInstructorRepository.findById(instructorId)
                .filter(entity -> entity.getAcademyId().equals(academyId) && entity.getDeletedAt() == null)
                .orElseThrow(() -> new NotFoundException(InstructorErrorCode.INSTRUCTOR_NOT_FOUND));
    }

    /** MySQL은 제약 이름을 "instructor.uk_instructor_name_active"처럼 테이블 이름을 붙여 준다. */
    private static boolean violates(DataIntegrityViolationException e, String constraint) {
        return e.getCause() instanceof ConstraintViolationException cause
                && cause.getConstraintName() != null
                && cause.getConstraintName().endsWith(constraint);
    }
}
