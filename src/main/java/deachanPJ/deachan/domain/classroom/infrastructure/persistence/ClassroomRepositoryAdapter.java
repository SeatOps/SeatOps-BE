package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.domain.classroom.domain.exception.ClassroomErrorCode;
import deachanPJ.deachan.domain.classroom.domain.model.Classroom;
import deachanPJ.deachan.domain.classroom.domain.model.ClassroomSummary;
import deachanPJ.deachan.domain.classroom.domain.repository.ClassroomRepository;
import deachanPJ.deachan.global.error.ConflictException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ClassroomRepositoryAdapter implements ClassroomRepository {

    private final SpringDataClassroomRepository springDataClassroomRepository;
    private final ClassroomPersistenceMapper mapper;

    @Override
    public boolean existsByName(Long academyId, String name) {
        return springDataClassroomRepository.existsByAcademyIdAndNameAndDeletedAtIsNull(academyId, name);
    }

    // 바로 flush해 이름 중복을 여기서 구분. 미루면 좌석 번호 중복과 섞임
    @Override
    public Classroom save(Classroom classroom) {
        ClassroomJpaEntity entity = ClassroomJpaEntity.builder()
                .academyId(classroom.academyId())
                .name(classroom.name())
                .build();
        try {
            return mapper.toDomain(springDataClassroomRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(ClassroomErrorCode.CLASSROOM_NAME_DUPLICATED);
        }
    }

    @Override
    public Optional<Classroom> findById(Long academyId, Long classroomId) {
        return springDataClassroomRepository.findByIdAndAcademyIdAndDeletedAtIsNull(classroomId, academyId)
                .map(mapper::toDomain);
    }

    @Override
    public List<ClassroomSummary> findSummaries(Long academyId) {
        return springDataClassroomRepository.findSummaries(academyId).stream()
                .map(row -> new ClassroomSummary(
                        row.getClassroomId(), row.getName(), row.getRowCount(), row.getColCount(),
                        row.getSeatCount(), row.getVersionNo(), row.getUpdatedAt()))
                .toList();
    }
}
