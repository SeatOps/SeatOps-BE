package deachanPJ.deachan.domain.auth.infrastructure.redis;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodePolicy;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.domain.auth.domain.model.IssueResult;
import deachanPJ.deachan.domain.auth.domain.model.VerifyResult;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodePort;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;

@Component
@RequiredArgsConstructor
public class RedisEmailCodeAdapter implements EmailCodePort {

    private static final String CODE_PREFIX = "verify:"; // 인증 번호
    private static final String FAIL_PREFIX = "verify-fail:"; // 틀린 횟수
    private static final String DAILY_PREFIX = "verify-daily:"; // 오늘 요청 횟수
    private static final String TTL_SECONDS = String.valueOf(EmailCodePolicy.TTL.toSeconds());
    private static final String MAX_FAILURES = String.valueOf(EmailCodePolicy.MAX_FAILURES);
    private static final String DAILY_LIMIT = String.valueOf(EmailCodePolicy.DAILY_LIMIT);
    // 남은 수명이 2분보다 길면 보낸 지 3분 미만
    private static final String RESEND_BLOCK_MILLIS =
            String.valueOf(EmailCodePolicy.TTL.minus(EmailCodePolicy.RESEND_INTERVAL).toMillis());

    /** 간격 확인 → 하루 횟수 증가 → 번호 저장 → 틀린 횟수 삭제 */
    private static final RedisScript<Long> ISSUE = new DefaultRedisScript<>("""
            if redis.call('PTTL', KEYS[1]) > tonumber(ARGV[2]) then
                return -1
            end
            local count = redis.call('INCR', KEYS[3])
            if count == 1 then
                redis.call('PEXPIRE', KEYS[3], ARGV[3])
            end
            if count > tonumber(ARGV[4]) then
                return -2
            end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[5])
            redis.call('DEL', KEYS[2])
            return 1
            """, Long.class);

    /** 시도 초과 확인 → 번호 비교 → 틀리면 횟수 증가, 5회째에 번호 삭제. 맞으면 남은 초 반환하고, ARGV[4]가 1이면 번호 삭제 */
    private static final RedisScript<Long> VERIFY = new DefaultRedisScript<>("""
            if tonumber(redis.call('GET', KEYS[2]) or '0') >= tonumber(ARGV[2]) then
                return -2
            end
            local stored = redis.call('GET', KEYS[1])
            if not stored then
                return -1
            end
            if stored == ARGV[1] then
                local remaining = math.max(1, math.ceil(redis.call('PTTL', KEYS[1]) / 1000))
                if ARGV[4] == '1' then
                    redis.call('DEL', KEYS[1], KEYS[2])
                end
                return remaining
            end
            local fails = redis.call('INCR', KEYS[2])
            if fails == 1 then
                redis.call('EXPIRE', KEYS[2], ARGV[3])
            end
            if fails >= tonumber(ARGV[2]) then
                redis.call('DEL', KEYS[1])
                return -2
            end
            return -1
            """, Long.class);

    private final StringRedisTemplate redisTemplate;
    private final Clock clock;


    @Override
    public IssueResult issue(EmailCodePurpose purpose, String email, String code) {
        String id = email.toLowerCase(Locale.ROOT);
        Long result = RedisFailClosed.call(() -> redisTemplate.execute(ISSUE,
                List.of(CODE_PREFIX + purpose + ":" + id, FAIL_PREFIX + purpose + ":" + id, DAILY_PREFIX + id),
                code, RESEND_BLOCK_MILLIS, millisUntilMidnight(), DAILY_LIMIT, TTL_SECONDS));

        return switch (result.intValue()) {
            case 1 -> IssueResult.ISSUED;
            case -1 -> IssueResult.TOO_SOON;
            case -2 -> IssueResult.DAILY_EXCEEDED;
            default -> throw new IllegalStateException("알 수 없는 발급 결과: " + result);
        };
    }

    @Override
    public VerifyResult verify(EmailCodePurpose purpose, String email, String code) {
        return check(purpose, email, code, false);
    }

    @Override
    public VerifyResult consume(EmailCodePurpose purpose, String email, String code) {
        return check(purpose, email, code, true);
    }

    private VerifyResult check(EmailCodePurpose purpose, String email, String code, boolean deleteOnMatch) {
        String id = email.toLowerCase(Locale.ROOT);
        Long result = RedisFailClosed.call(() -> redisTemplate.execute(VERIFY,
                List.of(CODE_PREFIX + purpose + ":" + id, FAIL_PREFIX + purpose + ":" + id),
                code, MAX_FAILURES, TTL_SECONDS, deleteOnMatch ? "1" : "0"));

        if (result > 0) {
            return VerifyResult.matched(result.intValue());
        }

        return switch (result.intValue()) {
            case -1 -> VerifyResult.mismatched();
            case -2 -> VerifyResult.tooManyAttempts();
            default -> throw new IllegalStateException("알 수 없는 확인 결과: " + result);
        };
    }

    /** 초 단위는 소수점이 버려져 자정 전에 만료되므로 밀리초. 0이면 키가 바로 지워져 최소 1 */
    private String millisUntilMidnight() {
        ZonedDateTime now = ZonedDateTime.now(clock);
        ZonedDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.getZone());
        return String.valueOf(Math.max(1, Duration.between(now, midnight).toMillis()));
    }
}
