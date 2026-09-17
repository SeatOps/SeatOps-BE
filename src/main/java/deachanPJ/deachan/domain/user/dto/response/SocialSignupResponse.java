package deachanPJ.deachan.domain.user.dto.response;

import deachanPJ.deachan.domain.user.entity.UserEntity;

public record SocialSignupResponse(
        String nickname,
        String attendanceNumber,
        String message,
        String accessToken,  // 추가
        String refreshToken // 추가
) {
    public static SocialSignupResponse from(UserEntity user, String message, String accessToken, String refreshToken) {
        return new SocialSignupResponse(
                user.getNickname(),
                user.getAttendanceNumber(),
                message,
                accessToken,
                refreshToken
        );
    }
}
