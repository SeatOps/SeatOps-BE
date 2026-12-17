package deachanPJ.deachan.domain.user.application.usecase;

import java.util.stream.Stream;

public record CreateFirstSuperAdminCommand(String loginId, String password, String name, String email) {

    public boolean isEmpty() {
        return values().allMatch(String::isBlank);
    }

    public boolean isComplete() {
        return values().noneMatch(String::isBlank);
    }

    private Stream<String> values() {
        return Stream.of(loginId, password, name, email);
    }

    /** 비밀번호와 이메일이 로그에 찍히지 않게 한다. */
    @Override
    public String toString() {
        return "CreateFirstSuperAdminCommand[loginId=" + loginId + "]";
    }
}
