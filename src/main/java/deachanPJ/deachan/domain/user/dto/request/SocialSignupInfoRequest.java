package deachanPJ.deachan.domain.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// 소셜로그인 유저 추가 정보 기입 리퀘스트
public record SocialSignupInfoRequest(
        @NotBlank(message = "이름(닉네임)은 필수 입력입니다.")
        String nickname,

        @NotBlank(message = "출결번호는 필수 입력입니다.")
        @Pattern(regexp = "^\\d{4}$", message = "출결번호는 숫자 4자리여야 합니다.")
        String attendanceNumber,

        @NotBlank(message = "부모님 핸드폰 번호는 필수 입력입니다.")
        String parentPhoneNumber
) {
}
