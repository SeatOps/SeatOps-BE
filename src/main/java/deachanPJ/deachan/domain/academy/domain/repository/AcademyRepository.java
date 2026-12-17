package deachanPJ.deachan.domain.academy.domain.repository;

import deachanPJ.deachan.domain.academy.domain.model.Academy;

import java.util.Optional;

public interface AcademyRepository {

    Optional<Academy> findById(Long academyId);
}
