package deachanPJ.deachan.domain.user.application.usecase;

import java.time.LocalDateTime;

public record InviteAdminResult(Long invitationId, LocalDateTime expiresAt, boolean resent) {
}