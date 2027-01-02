package deachanPJ.deachan.domain.auth.application.usecase;

public record ResetPasswordCommand(String username, String email, String code, String newPassword) {

    @Override
    public String toString() {
        return "ResetPasswordCommand[username=" + username + "]";
    }
}
