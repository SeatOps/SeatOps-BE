package deachanPJ.deachan.domain.auth.domain.exception;

import deachanPJ.deachan.global.error.DomainException;

/** 423. 연속 실패로 잠긴 아이디. */
public class LoginLockedException extends DomainException {

    public LoginLockedException() {
        super(AuthErrorCode.LOGIN_LOCKED);
    }
}
