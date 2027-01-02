package deachanPJ.deachan.domain.auth.infrastructure.redis;

import deachanPJ.deachan.domain.auth.domain.repository.LoginAttemptPort;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/** login-fail:{username} = 실패 횟수, login-lock:{username} = 잠금 표시. 첫 실패부터 30분 안에 5번 틀리면 30분 잠근다. */
@Component
@RequiredArgsConstructor
public class RedisLoginAttemptAdapter implements LoginAttemptPort {

    private static final String FAIL_PREFIX = "login-fail:";
    private static final String LOCK_PREFIX = "login-lock:";
    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(30);

    /** 동시에 틀려도 횟수를 빠뜨리지 않고, 만료 없는 카운터가 남지 않게 한 번에 처리한다. */
    private static final RedisScript<Long> RECORD_FAILURE = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[2])
            end
            if count >= tonumber(ARGV[1]) then
                redis.call('SET', KEYS[2], '1', 'EX', ARGV[2])
                redis.call('DEL', KEYS[1])
                return 1
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean isLocked(String username) {
        return RedisFailClosed.call(() -> redisTemplate.hasKey(LOCK_PREFIX + username));
    }

    @Override
    public boolean recordFailure(String username) {
        Long locked = RedisFailClosed.call(() -> redisTemplate.execute(RECORD_FAILURE,
                List.of(FAIL_PREFIX + username, LOCK_PREFIX + username),
                String.valueOf(MAX_FAILURES), String.valueOf(WINDOW.toSeconds())));
        return locked == 1;
    }

    @Override
    public void clearFailures(String username) {
        RedisFailClosed.call(() -> redisTemplate.delete(FAIL_PREFIX + username));
    }

    @Override
    public void unlock(String username) {
        RedisFailClosed.call(() -> redisTemplate.delete(List.of(FAIL_PREFIX + username, LOCK_PREFIX + username)));
    }
}
