package deachanPJ.deachan.domain.user.application.usecase;

public interface AdminInvitationUseCase {

    InviteAdminResult invite(InviteAdminCommand command);

    /** @return 만든 계정의 아이디 */
    String accept(AcceptInvitationCommand command);
}