package deachanPJ.deachan.domain.auth.presentation.api.request;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record VerifyEmailCodeRequest(
        @NotNull(message = "인증번호를 쓰는 곳을 보내 주세요")
        EmailCodePurpose purpose,

        @NotBlank(message = "이메일을 입력해 주세요")
        @Email(message = "이메일 형식이 올바르지 않습니다")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해 주세요")
        String email,

        @NotNull(message = "인증번호를 입력해 주세요")
        @Pattern(regexp = "^\\d{6}$", message = "인증번호는 숫자 6자리입니다")
        String code
) {

    @Override
    public String toString() {
        return "VerifyEmailCodeRequest[purpose=" + purpose + "]";
    }
}
