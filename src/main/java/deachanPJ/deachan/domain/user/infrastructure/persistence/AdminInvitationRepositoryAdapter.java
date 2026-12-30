package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.model.AdminInvitation;
import deachanPJ.deachan.domain.user.domain.repository.AdminInvitationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AdminInvitationRepositoryAdapter implements AdminInvitationRepository {

    private final SpringDataAdminInvitationRepository springDataAdminInvitationRepository;
    private final AdminInvitationPersistenceMapper adminInvitationPersistenceMapper;

    @Override
    public List<AdminInvitation> findValidByUsername(String username, LocalDateTime now) {
        return springDataAdminInvitationRepository.findValidByUsername(username, now).stream()
                .map(adminInvitationPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<AdminInvitation> findValidByTokenHash(byte[] tokenHash, LocalDateTime now) {
        return springDataAdminInvitationRepository.findValidByTokenHash(tokenHash, now)
                .map(adminInvitationPersistenceMapper::toDomain);
    }

    /** 새 초대 저장 전용. 상태 변경은 markUsed·expire 사용 */
    @Override
    public AdminInvitation save(AdminInvitation invitation) {
        if (invitation.getId() != null) {
            throw new UnsupportedOperationException("기존 초대 수정 미지원");
        }
        return adminInvitationPersistenceMapper.toDomain(springDataAdminInvitationRepository.save(
                adminInvitationPersistenceMapper.toEntity(invitation)));
    }

    @Override
    public boolean markUsed(Long academyId, Long invitationId, LocalDateTime expiresAt, LocalDateTime now) {
        return springDataAdminInvitationRepository.markUsed(academyId, invitationId, expiresAt, now) == 1;
    }

    @Override
    public boolean expire(Long academyId, Long invitationId, LocalDateTime expiresAt, LocalDateTime now) {
        return springDataAdminInvitationRepository.expire(academyId, invitationId, expiresAt, now) == 1;
    }
}
