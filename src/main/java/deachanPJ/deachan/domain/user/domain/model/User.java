package deachanPJ.deachan.domain.user.domain.model;

import deachanPJ.deachan.global.security.Role;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Locale;

/** 계정. 비밀번호 해시와 이메일이 로그에 찍히지 않게 toString을 만들지 않는다. */
@Getter
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class User {

    private final Long id;
    /** 슈퍼어드민만 null */
    private final Long academyId;
    private final Role role;
    private final UserStatus status;
    /** 정지일 때만 값이 있다 */
    private final SuspendedReason suspendedReason;
    private final String username;
    private final String password;
    private final String name;
    private final String email;

    public static User createSuperAdmin(String username, String password, String name, String email) {
        return new User(null, null, Role.SUPER_ADMIN, UserStatus.ACTIVE, null, username, password, name, email);
    }

    public static User createAcademyAdmin(
            Long academyId, String username, String password, String name, String email) {
        return new User(null, academyId, Role.ACADEMY_ADMIN, UserStatus.ACTIVE, null, username, password, name, email);
    }

    public static User reconstruct(
            Long id, Long academyId, Role role, UserStatus status, SuspendedReason suspendedReason,
            String username, String password, String name, String email) {
        return new User(id, academyId, role, status, suspendedReason, username, password, name, email);
    }

    /** 아이디 찾기·비밀번호 재설정 대상. 학생·원장이고 이메일이 대소문자만 다른 경우까지 일치(DB는 악센트도 같게 봄) */
    public boolean isRecoverableBy(String inputEmail) {
        return (role == Role.STUDENT || role == Role.ACADEMY_ADMIN)
                && email.toLowerCase(Locale.ROOT).equals(inputEmail.toLowerCase(Locale.ROOT));
    }

    public boolean isPending() {
        return status == UserStatus.PENDING;
    }

    public boolean isSuspended() {
        return status == UserStatus.SUSPENDED;
    }
}
