package deachanPJ.deachan.domain.user.dto.request;

public record PasswordVerifyRequest(
        String username,
        String nickname,
        String attendanceNumber
) {}
