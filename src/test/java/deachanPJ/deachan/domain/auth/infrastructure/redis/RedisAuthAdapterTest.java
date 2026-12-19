package deachanPJ.deachan.domain.auth.infrastructure.redis;

import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.model.RefreshSession;
import deachanPJ.deachan.domain.auth.domain.model.RotationResult;
import deachanPJ.deachan.global.error.ServiceUnavailableException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/** 인증용 Redis 어댑터 두 개의 Lua를 실제 Redis에서 확인한다. Spring 컨텍스트는 띄우지 않는다. */
class RedisAuthAdapterTest {

    private static final RefreshSession PHONE = new RefreshSession(72L, "phone");
    private static final RefreshSession LAPTOP = new RefreshSession(72L, "laptop");
    private static final RefreshSession OTHER_USER = new RefreshSession(73L, "phone");
    private static final long FOURTEEN_DAYS = Duration.ofDays(14).toSeconds();

    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redis;

    private final RedisRefreshSessionAdapter sessions = new RedisRefreshSessionAdapter(redis);
    private final RedisLoginAttemptAdapter attempts = new RedisLoginAttemptAdapter(redis);

    @BeforeAll
    static void start() {
        REDIS.start();
        connectionFactory = connect(REDIS.getHost(), REDIS.getMappedPort(6379));
        redis = new StringRedisTemplate(connectionFactory);
    }

    @AfterAll
    static void stop() {
        connectionFactory.destroy();
        REDIS.stop();
    }

    @BeforeEach
    void flush() {
        redis.delete(redis.keys("*"));
    }

    @Test
    @DisplayName("토큰 원문이 아니라 SHA-256을 14일 동안 저장하고, 기기마다 세션이 따로다")
    void storesHashPerSession() {
        sessions.replace(PHONE, "token-a");
        sessions.replace(LAPTOP, "token-b");

        assertThat(redis.opsForValue().get("refresh:72:phone")).matches("[0-9a-f]{64}")
                .isNotEqualTo(redis.opsForValue().get("refresh:72:laptop"));
        assertThat(redis.opsForSet().members("refresh-sessions:72")).containsExactlyInAnyOrder("phone", "laptop");
        assertThat(redis.getExpire("refresh:72:phone")).isCloseTo(FOURTEEN_DAYS, within(5L));
        assertThat(redis.getExpire("refresh-sessions:72")).isCloseTo(FOURTEEN_DAYS, within(5L));
    }

    @Test
    @DisplayName("회전하면 만료가 다시 14일이 되고 새 토큰만 통하며 다른 기기는 그대로다")
    void rotates() {
        sessions.replace(PHONE, "token-a");
        sessions.replace(LAPTOP, "laptop-a");
        redis.expire("refresh:72:phone", Duration.ofMinutes(1));
        redis.expire("refresh-sessions:72", Duration.ofMinutes(1));

        assertThat(sessions.rotate(PHONE, "token-a", "token-b")).isEqualTo(RotationResult.ROTATED);

        assertThat(redis.getExpire("refresh:72:phone")).isCloseTo(FOURTEEN_DAYS, within(5L));
        assertThat(redis.getExpire("refresh-sessions:72")).isCloseTo(FOURTEEN_DAYS, within(5L));
        assertThat(sessions.rotate(PHONE, "token-b", "token-c")).isEqualTo(RotationResult.ROTATED);
        assertThat(sessions.rotate(LAPTOP, "laptop-a", "laptop-b")).isEqualTo(RotationResult.ROTATED);
    }

    @Test
    @DisplayName("이미 쓴 토큰이 다시 오면 그 사용자의 모든 기기를 끊고 다른 사용자는 건드리지 않는다")
    void reuseRevokesEverySessionOfUser() {
        sessions.replace(PHONE, "token-a");
        sessions.replace(LAPTOP, "laptop-a");
        sessions.replace(OTHER_USER, "other-a");
        sessions.rotate(PHONE, "token-a", "token-b");

        assertThat(sessions.rotate(PHONE, "token-a", "token-x")).isEqualTo(RotationResult.REUSE_DETECTED);

        assertThat(sessions.rotate(PHONE, "token-b", "token-c")).isEqualTo(RotationResult.SESSION_MISSING);
        assertThat(sessions.rotate(LAPTOP, "laptop-a", "laptop-b")).isEqualTo(RotationResult.SESSION_MISSING);
        assertThat(redis.keys("refresh*:72*")).isEmpty();
        assertThat(sessions.rotate(OTHER_USER, "other-a", "other-b")).isEqualTo(RotationResult.ROTATED);
    }

    @RepeatedTest(20)
    @DisplayName("같은 토큰으로 동시에 회전하면 하나만 성공하고 다른 하나는 재사용으로 잡힌다")
    void concurrentRotation() throws Exception {
        sessions.replace(PHONE, "token-a");
        CyclicBarrier start = new CyclicBarrier(2);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            List<Future<RotationResult>> results = Stream.of("token-b", "token-c")
                    .map(next -> executor.submit(() -> {
                        start.await();
                        return sessions.rotate(PHONE, "token-a", next);
                    }))
                    .toList();

            assertThat(List.of(results.get(0).get(), results.get(1).get()))
                    .containsExactlyInAnyOrder(RotationResult.ROTATED, RotationResult.REUSE_DETECTED);
        }
    }

    @Test
    @DisplayName("로그아웃은 그 기기만 끊고, 여러 사용자 끊기는 받은 사용자의 세션을 모두 지운다")
    void revokes() {
        RefreshSession untouched = new RefreshSession(74L, "phone");
        for (RefreshSession session : List.of(PHONE, LAPTOP, OTHER_USER, untouched)) {
            sessions.replace(session, "token-a");
        }

        sessions.revoke(PHONE, "token-a");
        assertThat(sessions.rotate(PHONE, "token-a", "token-b")).isEqualTo(RotationResult.SESSION_MISSING);
        assertThat(redis.opsForSet().members("refresh-sessions:72")).containsExactly("laptop");

        sessions.revokeAll(List.of());
        sessions.revokeAll(List.of(72L, 73L, 99L));
        assertThat(redis.keys("refresh*")).containsExactlyInAnyOrder("refresh:74:phone", "refresh-sessions:74");
    }

    @Test
    @DisplayName("이미 회전된 옛 토큰으로 로그아웃해도 현재 세션과 다른 기기는 그대로다")
    void staleTokenLogoutKeepsSession() {
        sessions.replace(PHONE, "token-a");
        sessions.replace(LAPTOP, "laptop-a");
        sessions.replace(OTHER_USER, "other-a");
        sessions.rotate(PHONE, "token-a", "token-b");

        sessions.revoke(PHONE, "token-a");

        assertThat(redis.opsForSet().members("refresh-sessions:72")).containsExactlyInAnyOrder("phone", "laptop");
        assertThat(sessions.rotate(PHONE, "token-b", "token-c")).isEqualTo(RotationResult.ROTATED);
        assertThat(sessions.rotate(LAPTOP, "laptop-a", "laptop-b")).isEqualTo(RotationResult.ROTATED);
        assertThat(sessions.rotate(OTHER_USER, "other-a", "other-b")).isEqualTo(RotationResult.ROTATED);
    }

    @Test
    @DisplayName("만료된 세션의 토큰으로 로그아웃하면 목록에 남은 sid만 치운다")
    void expiredSessionLogoutCleansIndex() {
        sessions.replace(PHONE, "token-a");
        sessions.replace(LAPTOP, "laptop-a");
        sessions.replace(OTHER_USER, "other-a");
        redis.delete("refresh:72:phone");

        sessions.revoke(PHONE, "token-a");

        assertThat(redis.opsForSet().members("refresh-sessions:72")).containsExactly("laptop");
        assertThat(sessions.rotate(LAPTOP, "laptop-a", "laptop-b")).isEqualTo(RotationResult.ROTATED);
        assertThat(sessions.rotate(OTHER_USER, "other-a", "other-b")).isEqualTo(RotationResult.ROTATED);
    }

    @Test
    @DisplayName("로그아웃 없이 만료된 기기는 다음 로그인 때 목록에서 사라진다")
    void cleansExpiredSessionIds() {
        sessions.replace(PHONE, "token-a");
        redis.delete("refresh:72:phone");

        sessions.replace(LAPTOP, "token-b");

        assertThat(redis.opsForSet().members("refresh-sessions:72")).containsExactly("laptop");
    }

    @Test
    @DisplayName("5번째 실패에 30분 잠기고 횟수는 지워진다. 그 전에 성공하면 처음부터 다시 센다")
    void locksAfterFiveFailures() {
        for (int i = 0; i < 4; i++) {
            assertThat(attempts.recordFailure("hong123")).isFalse();
        }
        assertThat(redis.getExpire("login-fail:hong123")).isCloseTo(1800L, within(5L));
        attempts.clearFailures("hong123");

        for (int i = 0; i < 4; i++) {
            assertThat(attempts.recordFailure("hong123")).isFalse();
        }
        assertThat(attempts.isLocked("hong123")).isFalse();
        assertThat(attempts.recordFailure("hong123")).isTrue();

        assertThat(attempts.isLocked("hong123")).isTrue();
        assertThat(attempts.isLocked("other")).isFalse();
        assertThat(redis.getExpire("login-lock:hong123")).isCloseTo(1800L, within(5L));
        assertThat(redis.hasKey("login-fail:hong123")).isFalse();
    }

    @Test
    @DisplayName("Redis에 연결할 수 없으면 통과시키지 않고 503 예외를 던진다")
    void failsClosed() {
        LettuceConnectionFactory broken = connect("localhost", 1);
        try {
            StringRedisTemplate template = new StringRedisTemplate(broken);

            assertUnavailable(() -> new RedisRefreshSessionAdapter(template).rotate(PHONE, "token-a", "token-b"));
            assertUnavailable(() -> new RedisLoginAttemptAdapter(template).isLocked("hong123"));
        } finally {
            broken.destroy();
        }
    }

    private void assertUnavailable(Runnable command) {
        assertThatThrownBy(command::run).isInstanceOfSatisfying(ServiceUnavailableException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(AuthErrorCode.AUTH_UNAVAILABLE));
    }

    private static LettuceConnectionFactory connect(String host, int port) {
        LettuceConnectionFactory factory = new LettuceConnectionFactory(
                new RedisStandaloneConfiguration(host, port),
                LettuceClientConfiguration.builder().commandTimeout(Duration.ofSeconds(2)).build());
        factory.afterPropertiesSet();
        factory.start();
        return factory;
    }
}
