package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.global.security.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

public interface SpringDataUserRepository extends JpaRepository<UserJpaEntity, Long> {

    Optional<UserJpaEntity> findByUsername(String username);

    boolean existsByRole(Role role);

    boolean existsByUsername(String username);

    boolean existsByAcademyIdAndEmail(Long academyId, String email);

    List<UserJpaEntity> findAllByEmail(String email);

    /** 벌크 UPDATE는 감사 기능을 거치지 않아 updatedAt 직접 설정 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update UserJpaEntity u set u.password = :password, u.updatedAt = :now "
            + "where u.id = :userId and u.academyId = :academyId")
    int updatePassword(@Param("academyId") Long academyId, @Param("userId") Long userId,
                       @Param("password") String password, @Param("now") LocalDateTime now);
}
