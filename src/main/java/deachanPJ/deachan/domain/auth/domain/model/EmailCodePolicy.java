package deachanPJ.deachan.domain.auth.domain.model;

import java.time.Duration;

/** 인증번호의 수명과 횟수 제한 */
public final class EmailCodePolicy {

    public static final Duration TTL = Duration.ofMinutes(5);
    public static final Duration RESEND_INTERVAL = Duration.ofMinutes(3);
    /** 이메일당 하루 발송 횟수(용도 합산) */
    public static final int DAILY_LIMIT = 5;
    public static final int MAX_FAILURES = 5;

    private EmailCodePolicy() {
    }
}
