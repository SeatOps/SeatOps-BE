package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.global.security.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SpringDataUserRepository extends JpaRepository<UserJpaEntity, Long> {

    Optional<UserJpaEntity> findByUsername(String username);

    boolean existsByRole(Role role);

    boolean existsByUsername(String username);

    boolean existsByAcademyIdAndEmail(Long academyId, String email);

    List<UserJpaEntity> findAllByEmail(String email);
}
