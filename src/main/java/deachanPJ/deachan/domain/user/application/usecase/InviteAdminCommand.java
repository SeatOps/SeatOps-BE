package deachanPJ.deachan.domain.user.application.usecase;

public record InviteAdminCommand(Long academyId, String name, String username, String email) {

    @Override
    public String toString() {
        return "InviteAdminCommand[academyId=" + academyId + ", username=" + username + "]";
    }
}