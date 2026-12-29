package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataAcademyRepository extends JpaRepository<AcademyJpaEntity, Long> {

    boolean existsByName(String name);
}
