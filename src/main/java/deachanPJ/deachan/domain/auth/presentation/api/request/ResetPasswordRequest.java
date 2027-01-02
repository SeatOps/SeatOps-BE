package deachanPJ.deachan.domain.auth.presentation.api.request;

import deachanPJ.deachan.domain.auth.application.usecase.ResetPasswordCommand;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "아이디를 입력해 주세요")
        @Size(max = 30, message = "아이디는 30자 이하로 입력해 주세요")
        @Pattern(regexp = "[^\\s\\p{Cntrl}]*", message = "아이디에 공백이나 제어 문자를 넣을 수 없습니다")
        String username,

        @NotBlank(message = "이메일을 입력해 주세요")
        @Email(message = "이메일 형식이 올바르지 않습니다")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해 주세요")
        String email,

        @NotNull(message = "인증번호를 입력해 주세요")
        @Pattern(regexp = "^\\d{6}$", message = "인증번호는 숫자 6자리입니다")
        String code,

        @NotNull(message = "비밀번호를 입력해 주세요")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d!@#$%^&*()\\-_=+?~]{8,20}$",
                message = "비밀번호는 영문과 숫자를 포함해 8~20자로 입력해 주세요. 특수문자는 !@#$%^&*()-_=+?~ 만 쓸 수 있습니다")
        String newPassword
) {
    public ResetPasswordCommand toCommand() {
        return new ResetPasswordCommand(username, email, code, newPassword);
    }

    @Override
    public String toString() {
        return "ResetPasswordRequest[username=" + username + "]";
    }
}
