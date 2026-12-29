package deachanPJ.deachan.domain.user.application.usecase;

public record AcceptInvitationCommand(String token, String password, String username) {

    @Override
    public String toString() {
        return "AcceptInvitationCommand[username=" + username + "]";
    }
}