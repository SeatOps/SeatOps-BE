package deachanPJ.deachan.domain.user.dto.request;

public record VerifyExistingUserRequest(
        String nickname,
        String parentPhoneNumber,
        String attendanceNumber
) {
}
