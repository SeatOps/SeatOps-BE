package deachanPJ.deachan.domain.reservation.infrastructure.redis;

import deachanPJ.deachan.domain.reservation.domain.model.SeatGuardLease;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class RedisSeatGuardAdapterTest {

    @Test
    void usesSessionAndSeatIdWithFiveSecondExpiryAndOwnToken() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        given(redis.opsForValue()).willReturn(values);
        given(values.setIfAbsent(eq("seat-guard:300:5012"), any(String.class), eq(Duration.ofSeconds(5))))
                .willReturn(true);
        RedisSeatGuardAdapter adapter = new RedisSeatGuardAdapter(redis);

        SeatGuardLease lease = adapter.acquire(7L, 300L, 5012L);
        assertThat(lease.allowed()).isTrue();
        assertThat(lease.token()).isNotBlank();
        adapter.release(7L, 300L, 5012L, lease);

        verify(redis).execute(any(RedisScript.class), eq(List.of("seat-guard:300:5012")), eq(lease.token()));
    }

    @Test
    void redisFailureSkipsGuardAndLeavesDatabaseAsFinalJudge() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        given(redis.opsForValue()).willThrow(new DataAccessResourceFailureException("redis unavailable"));
        RedisSeatGuardAdapter adapter = new RedisSeatGuardAdapter(redis);

        SeatGuardLease lease = adapter.acquire(7L, 300L, 5012L);
        assertThat(lease).isEqualTo(SeatGuardLease.unavailable());
        adapter.release(7L, 300L, 5012L, lease);
        verify(redis).opsForValue();
        verifyNoMoreInteractions(redis);
    }
}
