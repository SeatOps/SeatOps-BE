package deachanPJ.deachan.domain.course.infrastructure.persistence;

import deachanPJ.deachan.domain.course.domain.exception.SubjectErrorCode;
import deachanPJ.deachan.domain.course.domain.model.Subject;
import deachanPJ.deachan.domain.course.domain.model.SubjectSummary;
import deachanPJ.deachan.domain.course.domain.repository.SubjectRepository;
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
public class SubjectRepositoryAdapter implements SubjectRepository {

    private static final String NAME_UNIQUE = "uk_subject_name_active";

    private final SpringDataSubjectRepository springDataSubjectRepository;
    private final SubjectPersistenceMapper subjectPersistenceMapper;

    @Override
    public Optional<Subject> findById(Long academyId, Long subjectId) {
        return springDataSubjectRepository.findByIdAndAcademyIdAndDeletedAtIsNull(subjectId, academyId)
                .map(subjectPersistenceMapper::toDomain);
    }

    @Override
    public Optional<Subject> findByIdForUpdate(Long academyId, Long subjectId) {
        return springDataSubjectRepository.findActiveForUpdate(academyId, subjectId)
                .map(subjectPersistenceMapper::toDomain);
    }

    @Override
    public List<SubjectSummary> findSummaries(Long academyId) {
        return springDataSubjectRepository.findSummaries(academyId).stream()
                .map(row -> new SubjectSummary(row.getSubjectId(), row.getName(), (int) row.getCourseCount()))
                .toList();
    }

    @Override
    public long countActiveCourses(Long academyId, Long subjectId) {
        return springDataSubjectRepository.countActiveCourses(academyId, subjectId);
    }

    @Override
    public Subject save(Subject subject) {
        SubjectJpaEntity entity = subject.id() == null
                ? SubjectJpaEntity.create(subject.academyId(), subject.name())
                : renamed(subject);
        try {
            return subjectPersistenceMapper.toDomain(springDataSubjectRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            if (violates(e, NAME_UNIQUE)) {
                throw new ConflictException(SubjectErrorCode.SUBJECT_NAME_DUPLICATED);
            }
            throw e;
        }
    }

    @Override
    public void delete(Long academyId, Long subjectId, LocalDateTime deletedAt) {
        SubjectJpaEntity entity = getActive(academyId, subjectId);
        entity.delete(deletedAt);
        springDataSubjectRepository.saveAndFlush(entity);
    }

    private SubjectJpaEntity renamed(Subject subject) {
        SubjectJpaEntity entity = getActive(subject.academyId(), subject.id());
        entity.rename(subject.name());
        return entity;
    }

    /**
     * 서비스가 같은 트랜잭션에서 이미 읽은 과목이면 PK 조회가 1차 캐시에서 꺼내 SQL이 나가지 않는다.
     * PK로만 찾으므로 학원과 삭제 여부는 여기서 다시 확인한다(빼면 다른 학원 과목을 고칠 수 있다).
     */
    private SubjectJpaEntity getActive(Long academyId, Long subjectId) {
        return springDataSubjectRepository.findById(subjectId)
                .filter(entity -> entity.getAcademyId().equals(academyId) && entity.getDeletedAt() == null)
                .orElseThrow(() -> new NotFoundException(SubjectErrorCode.SUBJECT_NOT_FOUND));
    }

    /** MySQL은 제약 이름을 "subject.uk_subject_name_active"처럼 테이블 이름을 붙여 준다. */
    private static boolean violates(DataIntegrityViolationException e, String constraint) {
        return e.getCause() instanceof ConstraintViolationException cause
                && cause.getConstraintName() != null
                && cause.getConstraintName().endsWith(constraint);
    }
}
