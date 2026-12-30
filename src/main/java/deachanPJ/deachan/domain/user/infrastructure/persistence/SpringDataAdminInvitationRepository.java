package deachanPJ.deachan.domain.user.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SpringDataAdminInvitationRepository extends JpaRepository<AdminInvitationJpaEntity, Long> {

    @Query("select i from AdminInvitationJpaEntity i "
            + "where i.username = :username and i.usedAt is null and i.expiresAt > :now")
    List<AdminInvitationJpaEntity> findValidByUsername(
            @Param("username") String username, @Param("now") LocalDateTime now);

    @Query("select i from AdminInvitationJpaEntity i "
            + "where i.tokenHash = :tokenHash and i.usedAt is null and i.expiresAt > :now")
    Optional<AdminInvitationJpaEntity> findValidByTokenHash(
            @Param("tokenHash") byte[] tokenHash, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AdminInvitationJpaEntity i set i.usedAt = :now "
            + "where i.id = :id and i.academyId = :academyId and i.usedAt is null "
            + "and i.expiresAt = :expiresAt and i.expiresAt > :now")
    int markUsed(@Param("academyId") Long academyId, @Param("id") Long id,
                 @Param("expiresAt") LocalDateTime expiresAt, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AdminInvitationJpaEntity i set i.expiresAt = :now "
            + "where i.id = :id and i.academyId = :academyId and i.usedAt is null "
            + "and i.expiresAt = :expiresAt")
    int expire(@Param("academyId") Long academyId, @Param("id") Long id,
               @Param("expiresAt") LocalDateTime expiresAt, @Param("now") LocalDateTime now);
}
