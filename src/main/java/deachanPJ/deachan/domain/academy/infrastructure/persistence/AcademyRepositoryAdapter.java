package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.global.error.ConflictException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AcademyRepositoryAdapter implements AcademyRepository {

    private final SpringDataAcademyRepository springDataAcademyRepository;
    private final AcademyPersistenceMapper academyPersistenceMapper;

    @Override
    public Optional<Academy> findById(Long academyId) {
        return springDataAcademyRepository.findById(academyId).map(academyPersistenceMapper::toDomain);
    }

    @Override
    public Academy save(Academy academy) {
        AcademyJpaEntity entity = AcademyJpaEntity.builder()
                .id(academy.id())
                .name(academy.name())
                .status(academy.status())
                .build();

        try {
            return academyPersistenceMapper
                    .toDomain(springDataAcademyRepository.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException(AcademyErrorCode.ACADEMY_NAME_DUPLICATED);
        }
    }

    @Override
    public boolean existsByName(String name) {
        return springDataAcademyRepository.existsByName(name);
    }

    @Override
    public List<AcademySummary> findSummaries(AcademySort sort) {
        return springDataAcademyRepository.findSummaries(sort.name()).stream()
                .map(row -> new AcademySummary(
                        row.getAcademyId(),
                        row.getName(),
                        AcademyStatus.valueOf(row.getStatus()),
                        row.getAdminCount(),
                        row.getCreatedAt()))
                .toList();
    }
}
