package deachanPJ.deachan.domain.auth.presentation.api.request;

import deachanPJ.deachan.domain.auth.application.usecase.SendEmailCodeCommand;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.global.security.LoginUser;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SendEmailCodeRequest(
        @NotNull(message = "인증번호를 쓰는 곳을 보내 주세요")
        EmailCodePurpose purpose,

        @NotBlank(message = "이메일을 입력해 주세요")
        @Email(message = "이메일 형식이 올바르지 않습니다")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해 주세요")
        String email,

        @Size(max = 30, message = "아이디는 30자까지 입력할 수 있습니다")
        String username
) {

    /** 로그인하지 않았으면 user는 null */
    public SendEmailCodeCommand toCommand(LoginUser user) {
        return user == null
                ? new SendEmailCodeCommand(purpose, email, username, null, null, null)
                : new SendEmailCodeCommand(purpose, email, username, user.userId(), user.role(), user.academyId());
    }

    @Override
    public String toString() {
        return "SendEmailCodeRequest[purpose=" + purpose + "]";
    }
}
