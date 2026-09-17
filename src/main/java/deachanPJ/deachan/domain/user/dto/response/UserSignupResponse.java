package deachanPJ.deachan.domain.user.dto.response;

import deachanPJ.deachan.domain.user.entity.UserEntity;

public record UserSignupResponse(
        String nickname,
        String attendanceNumber,
        String message
) {
    public static UserSignupResponse from(UserEntity user, String message) {
        return new UserSignupResponse(
                user.getNickname(),
                user.getAttendanceNumber(),
                message
        );
    }
}
