package deachanPJ.deachan.domain.auth.presentation.api.request;

import deachanPJ.deachan.domain.auth.application.usecase.LoginCommand;
import deachanPJ.deachan.domain.auth.domain.model.LoginEntry;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 길이 제한은 DB 컬럼(username 30자)과 BCrypt(72바이트)에서 왔다. 그보다 길면 맞는 계정이 있을 수 없다. */
public record LoginRequest(
        @NotBlank(message = "아이디를 입력해 주세요")
        @Size(max = 30, message = "아이디는 30자까지 입력할 수 있습니다")
        // 실패 로그에 아이디를 남기므로 줄바꿈 같은 문자로 로그를 꾸미지 못하게 한다
        @Pattern(regexp = "[^\\s\\p{Cntrl}]*", message = "아이디에 공백을 넣을 수 없습니다")
        String username,

        @NotBlank(message = "비밀번호를 입력해 주세요")
        @Size(max = 72, message = "비밀번호는 72자까지 입력할 수 있습니다")
        String password,

        @NotNull(message = "로그인 화면 종류를 보내 주세요")
        LoginEntry entry
) {

    public LoginCommand toCommand() {
        return new LoginCommand(username, password, entry);
    }

    /** 비밀번호가 로그에 찍히지 않게 한다. */
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", entry=" + entry + "]";
    }
}
