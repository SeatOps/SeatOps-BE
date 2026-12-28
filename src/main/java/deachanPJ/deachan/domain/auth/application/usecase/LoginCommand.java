package deachanPJ.deachan.domain.auth.application.usecase;

import deachanPJ.deachan.domain.auth.domain.model.LoginEntry;

public record LoginCommand(String username, String password, LoginEntry entry) {

    /** 비밀번호가 로그에 찍히지 않게 한다. */
    @Override
    public String toString() {
        return "LoginCommand[username=" + username + ", entry=" + entry + "]";
    }
}
