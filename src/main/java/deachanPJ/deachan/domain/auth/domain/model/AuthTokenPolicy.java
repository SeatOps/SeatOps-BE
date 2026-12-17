package deachanPJ.deachan.domain.auth.domain.model;

import java.time.Duration;

/** 토큰 수명. 리프레시 토큰의 수명은 JWT·Redis·쿠키가 같은 값을 쓴다. */
public final class AuthTokenPolicy {

    public static final Duration ACCESS_TTL = Duration.ofHours(1);
    public static final Duration REFRESH_TTL = Duration.ofDays(14);
    /** 학원 전환 토큰. 재발급이 없다 */
    public static final Duration SWITCH_TTL = Duration.ofMinutes(30);

    private AuthTokenPolicy() {
    }
}
