package deachanPJ.deachan.domain.user.domain.repository;

import deachanPJ.deachan.domain.user.domain.model.AdminInvitation;
import deachanPJ.deachan.global.security.NotTenantScoped;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// "유효" = 미사용 + 만료 전
public interface AdminInvitationRepository {

    @NotTenantScoped(reason = "아이디는 서비스 전체에서 유일하다")
    List<AdminInvitation> findValidByUsername(String username, LocalDateTime now);

    @NotTenantScoped(reason = "로그인 전에 토큰으로 수락한다")
    Optional<AdminInvitation> findValidByTokenHash(byte[] tokenHash, LocalDateTime now);

    AdminInvitation save(AdminInvitation invitation);

    // 유효하고 읽은 뒤 만료 시각이 그대로일 때만 사용 처리. 아니면 false
    boolean markUsed(Long academyId, Long invitationId, LocalDateTime expiresAt, LocalDateTime now);

    // 미사용이고 읽은 뒤 만료 시각이 그대로일 때만 만료 처리. 아니면 false
    boolean expire(Long academyId, Long invitationId, LocalDateTime expiresAt, LocalDateTime now);
}