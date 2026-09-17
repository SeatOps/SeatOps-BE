package deachanPJ.deachan.domain.classroom.dto.response.user;

import deachanPJ.deachan.domain.user.entity.UserEntity;
import lombok.Builder;

import java.time.LocalDateTime;

@Builder
public record AdminUserResponse( // 관리자용 목록 조회 용 DTO
                                 Long rowNum, // 조회용 번호 넘버
                                 Long userId, // 식별자 (필요할 수 있으니 포함 추천)
                                 String username, // 사용자 id
                                 String nickname,        // 닉네임
                                 String attendanceNumber, // 출결번호
                                 String parentPhoneNumber, // 부모님번호
                                 LocalDateTime createdDate // 가입일시
) {
    public static AdminUserResponse from(UserEntity user, Long rowNum) {
        return AdminUserResponse.builder()
                .rowNum(rowNum)
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .attendanceNumber(user.getAttendanceNumber())
                .parentPhoneNumber(user.getParentPhoneNumber())
                .createdDate(user.getCreatedDate())
                .build();
    }
}