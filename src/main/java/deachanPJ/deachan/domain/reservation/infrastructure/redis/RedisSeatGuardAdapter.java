package deachanPJ.deachan.domain.reservation.infrastructure.redis;

import deachanPJ.deachan.domain.reservation.domain.model.SeatGuardLease;
import deachanPJ.deachan.domain.reservation.domain.repository.SeatGuardRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** 빠른 선점 가드. Redis가 없어도 DB 유니크 제약으로 예약은 계속 처리한다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisSeatGuardAdapter implements SeatGuardRepository {

    private static final Duration TTL = Duration.ofSeconds(5);
    private static final RedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;

    @Override
    public SeatGuardLease acquire(Long academyId, Long sessionId, Long seatId) {
        String token = UUID.randomUUID().toString();
        try {
            return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(sessionId, seatId), token, TTL))
                    ? SeatGuardLease.acquired(token) : SeatGuardLease.busy();
        } catch (DataAccessException e) {
            log.warn("event=seat_guard_unavailable phase=acquire");
            return SeatGuardLease.unavailable();
        }
    }

    @Override
    public void release(Long academyId, Long sessionId, Long seatId, SeatGuardLease lease) {
        if (lease.token() == null) {
            return;
        }
        try {
            redis.execute(RELEASE, List.of(key(sessionId, seatId)), lease.token());
        } catch (DataAccessException e) {
            log.warn("event=seat_guard_unavailable phase=release");
        }
    }

    private String key(Long sessionId, Long seatId) {
        return "seat-guard:" + sessionId + ":" + seatId;
    }
}
