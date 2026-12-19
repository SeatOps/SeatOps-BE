package deachanPJ.deachan.domain.auth.infrastructure.redis;

import deachanPJ.deachan.domain.auth.domain.model.AuthTokenPolicy;
import deachanPJ.deachan.domain.auth.domain.model.RefreshSession;
import deachanPJ.deachan.domain.auth.domain.model.RotationResult;
import deachanPJ.deachan.domain.auth.domain.repository.RefreshSessionPort;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;

/**
 * refresh:{userId}:{sid} = 현재 리프레시 토큰의 SHA-256, refresh-sessions:{userId} = 그 사용자의 sid 목록(Set).
 * 두 키를 함께 바꾸는 일은 모두 Lua 한 번으로 해서 중간 상태가 남지 않는다.
 * 사용자의 모든 세션 키를 스크립트 안에서 만들기 때문에 Redis Cluster에서는 쓸 수 없다(지금은 단일 Redis).
 */
@Component
@RequiredArgsConstructor
public class RedisRefreshSessionAdapter implements RefreshSessionPort {

    private static final String SESSION_PREFIX = "refresh:";
    private static final String INDEX_PREFIX = "refresh-sessions:";
    private static final String TTL_SECONDS = String.valueOf(AuthTokenPolicy.REFRESH_TTL.toSeconds());

    /** 로그아웃하지 않고 만료된 세션의 sid가 목록에 쌓이지 않게 저장할 때 함께 치운다. */
    private static final RedisScript<Long> REPLACE = script("""
            for _, sid in ipairs(redis.call('SMEMBERS', KEYS[2])) do
                if redis.call('EXISTS', ARGV[4] .. sid) == 0 then
                    redis.call('SREM', KEYS[2], sid)
                end
            end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[2])
            redis.call('SADD', KEYS[2], ARGV[3])
            redis.call('EXPIRE', KEYS[2], ARGV[2])
            return 1
            """);

    private static final RedisScript<Long> ROTATE = script("""
            local stored = redis.call('GET', KEYS[1])
            if not stored then
                return 0
            end
            if stored ~= ARGV[1] then
                for _, sid in ipairs(redis.call('SMEMBERS', KEYS[2])) do
                    redis.call('DEL', ARGV[4] .. sid)
                end
                redis.call('DEL', KEYS[1], KEYS[2])
                return -1
            end
            redis.call('SET', KEYS[1], ARGV[2], 'EX', ARGV[3])
            redis.call('EXPIRE', KEYS[2], ARGV[3])
            return 1
            """);

    /**
     * 저장된 해시와 같을 때만 지운다. 세션이 이미 없으면 목록에 남은 sid만 치운다.
     * KEYS[1]=refresh:{userId}:{sid}, KEYS[2]=refresh-sessions:{userId}, ARGV[1]=sid, ARGV[2]=받은 토큰의 해시.
     */
    private static final RedisScript<Long> REVOKE = script("""
            local stored = redis.call('GET', KEYS[1])
            if stored and stored ~= ARGV[2] then
                return 0
            end
            redis.call('SREM', KEYS[2], ARGV[1])
            return redis.call('DEL', KEYS[1])
            """);

    private static final RedisScript<Long> REVOKE_ALL = script("""
            for i, index in ipairs(KEYS) do
                for _, sid in ipairs(redis.call('SMEMBERS', index)) do
                    redis.call('DEL', ARGV[i] .. sid)
                end
                redis.call('DEL', index)
            end
            return 1
            """);

    private final StringRedisTemplate redisTemplate;

    @Override
    public void replace(RefreshSession session, String refreshToken) {
        execute(REPLACE, keys(session),
                sha256(refreshToken), TTL_SECONDS, session.sessionId(), sessionKeyPrefix(session.userId()));
    }

    @Override
    public RotationResult rotate(RefreshSession session, String presentedToken, String nextToken) {
        Long result = execute(ROTATE, keys(session),
                sha256(presentedToken), sha256(nextToken), TTL_SECONDS, sessionKeyPrefix(session.userId()));
        return switch (result.intValue()) {
            case 1 -> RotationResult.ROTATED;
            case 0 -> RotationResult.SESSION_MISSING;
            case -1 -> RotationResult.REUSE_DETECTED;
            default -> throw new IllegalStateException("알 수 없는 회전 결과: " + result);
        };
    }

    @Override
    public void revoke(RefreshSession session, String presentedToken) {
        execute(REVOKE, keys(session), session.sessionId(), sha256(presentedToken));
    }

    @Override
    public void revokeAll(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return;
        }
        execute(REVOKE_ALL,
                userIds.stream().map(userId -> INDEX_PREFIX + userId).toList(),
                userIds.stream().map(this::sessionKeyPrefix).toArray());
    }

    private Long execute(RedisScript<Long> script, List<String> keys, Object... args) {
        return RedisFailClosed.call(() -> redisTemplate.execute(script, keys, args));
    }

    private List<String> keys(RefreshSession session) {
        return List.of(sessionKeyPrefix(session.userId()) + session.sessionId(), INDEX_PREFIX + session.userId());
    }

    private String sessionKeyPrefix(Long userId) {
        return SESSION_PREFIX + userId + ":";
    }

    private static RedisScript<Long> script(String lua) {
        return new DefaultRedisScript<>(lua, Long.class);
    }

    /** 토큰 원문은 저장하지 않는다. Redis가 새어 나가도 그 값으로 로그인할 수 없다. */
    private static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
