package deachanPJ.deachan.domain.user.presentation.api.request;

import deachanPJ.deachan.domain.user.application.usecase.AcceptInvitationCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AcceptInvitationRequest(
        @NotBlank(message = "초대 토큰이 없습니다")
        String token,

        @NotBlank(message = "비밀번호를 입력해 주세요")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d!@#$%^&*()\\-_=+?~]{8,20}$",
                message = "비밀번호는 영문과 숫자를 포함해 8~20자로 입력해 주세요. 특수문자는 !@#$%^&*()-_=+?~ 만 쓸 수 있습니다")
        String password,

        // 아이디 중복으로 인해 다시 고를 때만 보냄. 없으면 null
        @Pattern(regexp = "^[A-Za-z0-9]{4,12}$", message = "아이디는 영문·숫자 4~12자로 입력해 주세요")
        String username
) {
    public AcceptInvitationCommand toCommand() {
        return new AcceptInvitationCommand(token, password, username);
    }

    // 토큰과 비밀번호가 로그에 안찍히게
    @Override
    public String toString() {
        return "AcceptInvitationRequest[username=" + username + "]";
    }
}