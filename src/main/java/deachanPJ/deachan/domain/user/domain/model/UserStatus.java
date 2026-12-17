package deachanPJ.deachan.domain.user.domain.model;

public enum UserStatus {
    /** 가입 후 승인 대기. 로그인은 되지만 수업 조회·예약은 막힌다 */
    PENDING,
    ACTIVE,
    SUSPENDED
}
