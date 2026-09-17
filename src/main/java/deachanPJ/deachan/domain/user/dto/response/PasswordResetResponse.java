package deachanPJ.deachan.domain.user.dto.response;

import deachanPJ.deachan.domain.user.entity.UserEntity;

public record PasswordResetResponse(
        String nickname,
        String attendanceNumber,
        String message
) {
    public static PasswordResetResponse from(UserEntity user, String message) {
        return new PasswordResetResponse(
                user.getNickname(),
                user.getAttendanceNumber(),
                message
        );
    }
}
