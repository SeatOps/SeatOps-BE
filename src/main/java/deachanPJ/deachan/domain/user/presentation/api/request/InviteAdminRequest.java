package deachanPJ.deachan.domain.user.presentation.api.request;

import deachanPJ.deachan.domain.user.application.usecase.InviteAdminCommand;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record InviteAdminRequest(
        @NotBlank(message = "초대받는 관리자 이름을 입력해 주세요")
        @Size(max = 50, message = "이름은 50자 이하로 입력해 주세요")
        String name,

        @NotBlank(message = "학원 관리자 아이디를 입력해 주세요")
        @Pattern(regexp = "^[A-Za-z0-9]{4,12}$", message = "아이디는 영문·숫자 4~12자로 입력해 주세요")
        String username,

        @NotBlank(message = "본인 인증용 이메일을 입력해 주세요")
        @Email(message = "이메일 형식이 올바르지 않습니다")
        @Size(max = 100, message = "이메일은 100자 이하로 입력해 주세요")
        String email
) {
    public InviteAdminRequest {
        if (name != null) {
            name = name.trim();
        }
        if (email != null) {
            email = email.trim();
        }
    }

    public InviteAdminCommand toCommand(Long academyId) {
        return new InviteAdminCommand(academyId, name, username, email);
    }

    // 이메일 원본은 로그 안찍히게
    @Override
    public String toString() {
        return "InviteAdminRequest[username=" + username + "]";
    }
}
