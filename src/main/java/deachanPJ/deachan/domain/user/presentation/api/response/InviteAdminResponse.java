package deachanPJ.deachan.domain.user.presentation.api.response;

import deachanPJ.deachan.domain.user.application.usecase.InviteAdminResult;

import java.time.LocalDateTime;

public record InviteAdminResponse(Long invitationId, LocalDateTime expiresAt, boolean resent) {

    public static InviteAdminResponse from(InviteAdminResult result) {
        return new InviteAdminResponse(result.invitationId(), result.expiresAt(), result.resent());
    }
}