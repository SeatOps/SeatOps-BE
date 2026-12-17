package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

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
}
