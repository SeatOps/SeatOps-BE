package deachanPJ.deachan.domain.user.dto.response;

import deachanPJ.deachan.domain.user.entity.UserEntity;

public record FindUsernameResponse(
        String username,
        String updatedDate,
        String message
) {
    public static FindUsernameResponse from(UserEntity user, String message) {
        return new FindUsernameResponse(
                user.getUsername(),
                // 최종 수정정일 존재하면 수정일을, 없으면 가입일
                user.getUpdatedDate() != null
                        ? user.getUpdatedDate().toLocalDate().toString()
                        : user.getCreatedDate().toLocalDate().toString(),
                message
        );
    }
}
