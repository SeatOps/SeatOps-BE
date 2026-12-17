package deachanPJ.deachan.global.security;

/** 토큰을 거부한 이유. 서버 로그에만 남기고 응답은 모두 같은 401이다. */
public enum TokenFailure {
    MISSING,
    EXPIRED,
    INVALID_SIGNATURE,
    MALFORMED,
    WRONG_TYPE,
    INVALID_CLAIMS
}
