package deachanPJ.deachan.domain.user.dto.request;

public record FindUsernameRequest (
        String nickname,
        String parentPhoneNumber,
        String attendanceNumber
) {}
