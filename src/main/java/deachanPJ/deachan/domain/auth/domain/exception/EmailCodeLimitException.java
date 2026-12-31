package deachanPJ.deachan.domain.auth.domain.exception;

import deachanPJ.deachan.global.error.DomainException;

/** 429. 인증번호 요청·확인 횟수 제한 */
public class EmailCodeLimitException extends DomainException {

    public EmailCodeLimitException(AuthErrorCode errorCode) {
        super(errorCode);
    }
}
