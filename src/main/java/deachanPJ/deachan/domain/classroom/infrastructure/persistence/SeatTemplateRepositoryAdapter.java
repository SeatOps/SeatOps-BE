package deachanPJ.deachan.domain.classroom.infrastructure.persistence;

import deachanPJ.deachan.domain.classroom.domain.model.SeatTemplate;
import deachanPJ.deachan.domain.classroom.domain.repository.SeatTemplateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class SeatTemplateRepositoryAdapter implements SeatTemplateRepository {

    private final SpringDataSeatTemplateRepository springDataSeatTemplateRepository;
    private final ClassroomPersistenceMapper mapper;

    @Override
    public SeatTemplate save(SeatTemplate template) {
        return mapper.toDomain(springDataSeatTemplateRepository.save(SeatTemplateJpaEntity.builder()
                .academyId(template.academyId())
                .classroomId(template.classroomId())
                .name(template.name())
                .isDefault(template.isDefault())
                .build()));
    }

    @Override
    public Optional<SeatTemplate> findDefault(Long academyId, Long classroomId) {
        return springDataSeatTemplateRepository.findDefault(academyId, classroomId).map(mapper::toDomain);
    }
}
