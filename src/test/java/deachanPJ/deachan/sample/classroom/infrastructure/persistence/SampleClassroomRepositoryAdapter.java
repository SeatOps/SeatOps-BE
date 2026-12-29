package deachanPJ.deachan.sample.classroom.infrastructure.persistence;

import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.sample.classroom.domain.exception.SampleClassroomErrorCode;
import deachanPJ.deachan.sample.classroom.domain.model.SampleClassroom;
import deachanPJ.deachan.sample.classroom.domain.repository.SampleClassroomRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class SampleClassroomRepositoryAdapter implements SampleClassroomRepository {

    private final SpringDataSampleClassroomRepository springDataRepository;

    public SampleClassroomRepositoryAdapter(SpringDataSampleClassroomRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }

    @Override
    public Optional<SampleClassroom> findById(Long academyId, Long classroomId) {
        return springDataRepository.findByIdAndAcademyId(classroomId, academyId).map(this::toDomain);
    }

    @Override
    public SampleClassroom save(SampleClassroom classroom) {
        if (classroom.id() == null) {
            return toDomain(springDataRepository.save(
                    new SampleClassroomJpaEntity(classroom.academyId(), classroom.name())));
        }
        // 고칠 때도 academyId를 함께 걸어 다른 학원 행을 건드리지 않는다
        SampleClassroomJpaEntity entity = springDataRepository
                .findByIdAndAcademyId(classroom.id(), classroom.academyId())
                .orElseThrow(() -> new NotFoundException(SampleClassroomErrorCode.SAMPLE_CLASSROOM_NOT_FOUND));
        entity.name = classroom.name();
        return toDomain(entity);
    }

    private SampleClassroom toDomain(SampleClassroomJpaEntity entity) {
        return new SampleClassroom(entity.id, entity.academyId, entity.name);
    }
}
