package deachanPJ.deachan.domain.user.dto.response;

import deachanPJ.deachan.domain.user.entity.UserEntity;

public record CompleteExistingUserResponse(
        String username,        // 가입 완료된 로그인 아이디 (로그인 id)
        String nickname,        // 이름
        String attendanceNumber,// 출결번호
        String message          // 성공 메시지
) {
    public static CompleteExistingUserResponse from(UserEntity user, String message) {
        return new CompleteExistingUserResponse(
                user.getUsername(),
                user.getNickname(),
                user.getAttendanceNumber(),
                message
        );
    }
}
