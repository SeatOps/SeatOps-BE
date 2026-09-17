package deachanPJ.deachan.domain.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CompleteExistingUserRequest(
        Long userId, // 인증 단계에서 받은 PK (필수)

        // [수정] 4~12글자, 영어/숫자 허용 (규칙 통일)
        @NotBlank(message = "아이디는 필수 입력 값입니다.")
        @Pattern(regexp = "^[a-zA-Z0-9]{4,12}$", message = "영문을 포함해 4~12글자를 입력해주세요.")
        String username,

        @NotBlank(message = "비밀번호는 필수 입력 값입니다.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d$@$!%*#?&~^()=+\\-]{8,16}$",
                message = "비밀번호는 영어와 숫자를 포함하여 8~16자리를 입력해주세요.")
        String password,

        @NotBlank(message = "비밀번호 확인은 필수 입력 값입니다.")
        String passwordConfirm
) {}