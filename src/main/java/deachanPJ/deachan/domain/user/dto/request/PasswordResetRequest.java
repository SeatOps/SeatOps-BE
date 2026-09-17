package deachanPJ.deachan.domain.user.dto.request;

public record PasswordResetRequest(
        String username,
        String nickname,
        String attendanceNumber,
        String newPassword,
        String passwordConfirm
) {}