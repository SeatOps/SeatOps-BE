package deachanPJ.deachan.domain.auth.domain.repository;

import deachanPJ.deachan.global.security.NotTenantScoped;

/** 로그인 실패 횟수와 잠금. 저장소를 쓸 수 없으면 ServiceUnavailableException(503)을 던진다. */
@NotTenantScoped(reason = "로그인 전이라 학원을 모른다. 아이디는 서비스 전체에서 유일하다")
public interface LoginAttemptPort {

    boolean isLocked(String username);

    /** @return 이번 실패로 잠겼으면 true */
    boolean recordFailure(String username);

    void clearFailures(String username);

    /** 잠금과 실패 횟수를 모두 삭제. 본인 확인이 끝난 비밀번호 재설정용 */
    void unlock(String username);
}
