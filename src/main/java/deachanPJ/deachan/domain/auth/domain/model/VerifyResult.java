package deachanPJ.deachan.domain.auth.domain.model;

/** 확인 결과. 남은 초는 일치할 때만 의미 있음 */
public record VerifyResult(Status status, int expiresInSeconds) {

    public enum Status { MATCHED, MISMATCHED, TOO_MANY_ATTEMPTS }

    public static VerifyResult matched(int expiresInSeconds) {
        return new VerifyResult(Status.MATCHED, expiresInSeconds);
    }

    /** 번호가 다르거나 없음(만료 포함) */
    public static VerifyResult mismatched() {
        return new VerifyResult(Status.MISMATCHED, 0);
    }

    public static VerifyResult tooManyAttempts() {
        return new VerifyResult(Status.TOO_MANY_ATTEMPTS, 0);
    }
}
