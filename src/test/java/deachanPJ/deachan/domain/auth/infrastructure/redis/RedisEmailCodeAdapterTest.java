package deachanPJ.deachan.domain.auth.infrastructure.redis;

import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.domain.auth.domain.model.IssueResult;
import deachanPJ.deachan.domain.auth.domain.model.VerifyResult;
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

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.FIND_LOGIN_ID;
import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.PASSWORD_RESET;
import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.SIGNUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class RedisEmailCodeAdapterTest {

    private static final String EMAIL = "hong@example.com";
    private static final String CODE_KEY = "verify:PASSWORD_RESET:" + EMAIL;
    private static final String FAIL_KEY = "verify-fail:PASSWORD_RESET:" + EMAIL;
    private static final String DAILY_KEY = "verify-daily:" + EMAIL;

    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static LettuceConnectionFactory connectionFactory;
    private static StringRedisTemplate redis;

    private final RedisEmailCodeAdapter codes = adapter("2026-12-30T23:00:00+09:00");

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
    @DisplayName("번호를 5분 저장하고 하루 횟수는 자정까지 센다")
    void issue_storesCodeAndDailyCount() {
        assertThat(codes.issue(PASSWORD_RESET, EMAIL, "111111")).isEqualTo(IssueResult.ISSUED);

        assertThat(redis.opsForValue().get(CODE_KEY)).isEqualTo("111111");
        assertThat(redis.getExpire(CODE_KEY)).isCloseTo(300L, within(5L));
        assertThat(redis.opsForValue().get(DAILY_KEY)).isEqualTo("1");
        assertThat(redis.getExpire(DAILY_KEY)).isCloseTo(3600L, within(5L));
    }

    @Test
    @DisplayName("자정 직전에 보내도 오류가 나거나 만료 없는 카운터가 남지 않는다")
    void issue_nearMidnight() {
        RedisEmailCodeAdapter late = adapter("2026-12-30T23:59:59.900+09:00");

        assertThat(late.issue(PASSWORD_RESET, EMAIL, "111111")).isEqualTo(IssueResult.ISSUED);

        assertThat(redis.getExpire(DAILY_KEY, TimeUnit.MILLISECONDS)).isLessThanOrEqualTo(1000L).isNotEqualTo(-1L);
    }

    @Test
    @DisplayName("남은 시간의 소수 초를 버려 카운터가 자정보다 먼저 만료되지 않는다")
    void issue_dailyCountLastsUntilMidnight() {
        adapter("2026-12-30T23:59:58.100+09:00").issue(PASSWORD_RESET, EMAIL, "111111");

        assertThat(redis.getExpire(DAILY_KEY, TimeUnit.MILLISECONDS)).isBetween(1500L, 1900L);
    }

    @Test
    @DisplayName("3분 안의 재요청은 거절하고 기존 번호와 횟수를 둔다")
    void issue_tooSoon_keepsCode() {
        codes.issue(PASSWORD_RESET, EMAIL, "111111");

        redis.expire(CODE_KEY, Duration.ofSeconds(125));
        assertThat(codes.issue(PASSWORD_RESET, EMAIL, "222222")).isEqualTo(IssueResult.TOO_SOON);
        assertThat(redis.opsForValue().get(CODE_KEY)).isEqualTo("111111");
        assertThat(redis.opsForValue().get(DAILY_KEY)).isEqualTo("1");

        redis.expire(CODE_KEY, Duration.ofSeconds(120));
        assertThat(codes.issue(PASSWORD_RESET, EMAIL, "222222")).isEqualTo(IssueResult.ISSUED);
        assertThat(codes.verify(PASSWORD_RESET, EMAIL, "222222").status()).isEqualTo(VerifyResult.Status.MATCHED);
    }

    @Test
    @DisplayName("하루 5회는 용도를 합쳐 세고, 넘으면 번호를 바꾸지 않는다")
    void issue_dailyLimit_sumsPurposes() {
        redis.opsForValue().set(DAILY_KEY, "4", Duration.ofHours(1));

        assertThat(codes.issue(PASSWORD_RESET, EMAIL, "111111")).isEqualTo(IssueResult.ISSUED);
        redis.expire(CODE_KEY, Duration.ofSeconds(100));

        assertThat(codes.issue(FIND_LOGIN_ID, EMAIL, "222222")).isEqualTo(IssueResult.DAILY_EXCEEDED);
        assertThat(codes.issue(PASSWORD_RESET, EMAIL, "333333")).isEqualTo(IssueResult.DAILY_EXCEEDED);
        assertThat(redis.opsForValue().get(CODE_KEY)).isEqualTo("111111");
        assertThat(redis.hasKey("verify:FIND_LOGIN_ID:" + EMAIL)).isFalse();
    }

    @Test
    @DisplayName("5번째 오답에 번호를 지우고, 새로 받으면 다시 확인할 수 있다")
    void verify_fifthFailureDeletesCode() {
        codes.issue(PASSWORD_RESET, EMAIL, "111111");

        for (int i = 0; i < 4; i++) {
            assertThat(codes.verify(PASSWORD_RESET, EMAIL, "000000")).isEqualTo(VerifyResult.mismatched());
        }
        assertThat(redis.getExpire(FAIL_KEY)).isCloseTo(300L, within(5L));

        VerifyResult matched = codes.verify(PASSWORD_RESET, EMAIL, "111111");
        assertThat(matched.status()).isEqualTo(VerifyResult.Status.MATCHED);
        assertThat(matched.expiresInSeconds()).isBetween(295, 300);
        assertThat(redis.hasKey(CODE_KEY)).isTrue();

        assertThat(codes.verify(PASSWORD_RESET, EMAIL, "000000")).isEqualTo(VerifyResult.tooManyAttempts());
        assertThat(redis.hasKey(CODE_KEY)).isFalse();
        assertThat(codes.verify(PASSWORD_RESET, EMAIL, "111111")).isEqualTo(VerifyResult.tooManyAttempts());

        assertThat(codes.issue(PASSWORD_RESET, EMAIL, "222222")).isEqualTo(IssueResult.ISSUED);
        assertThat(codes.verify(PASSWORD_RESET, EMAIL, "222222").status()).isEqualTo(VerifyResult.Status.MATCHED);
    }

    @Test
    @DisplayName("번호가 없으면 틀린 횟수를 세지 않는다")
    void verify_withoutCode_isNotCounted() {
        assertThat(codes.verify(PASSWORD_RESET, EMAIL, "000000")).isEqualTo(VerifyResult.mismatched());

        assertThat(redis.keys("*")).isEmpty();
    }

    @Test
    @DisplayName("용도마다 번호가 다르고 이메일 대소문자는 같은 키를 쓴다")
    void separatesPurpose_ignoresCase() {
        codes.issue(PASSWORD_RESET, "Hong@Example.com", "111111");

        assertThat(codes.verify(SIGNUP, EMAIL, "111111")).isEqualTo(VerifyResult.mismatched());
        assertThat(codes.verify(PASSWORD_RESET, EMAIL, "111111").status()).isEqualTo(VerifyResult.Status.MATCHED);
        assertThat(codes.issue(PASSWORD_RESET, EMAIL, "222222")).isEqualTo(IssueResult.TOO_SOON);
    }

    @Test
    @DisplayName("consume은 맞으면 번호와 오답 횟수를 지워 한 번만 쓸 수 있다")
    void consume_onlyOnce() {
        codes.issue(PASSWORD_RESET, EMAIL, "111111");
        codes.verify(PASSWORD_RESET, EMAIL, "000000");

        assertThat(codes.consume(PASSWORD_RESET, EMAIL, "111111").status()).isEqualTo(VerifyResult.Status.MATCHED);

        assertThat(redis.hasKey(CODE_KEY)).isFalse();
        assertThat(redis.hasKey(FAIL_KEY)).isFalse();
        assertThat(redis.opsForValue().get(DAILY_KEY)).isEqualTo("1");
        assertThat(codes.consume(PASSWORD_RESET, EMAIL, "111111")).isEqualTo(VerifyResult.mismatched());
    }

    @Test
    @DisplayName("consume의 오답은 확인과 같은 횟수를 세고 5회째에 번호를 지운다")
    void consume_sharesFailures() {
        codes.issue(PASSWORD_RESET, EMAIL, "111111");
        for (int i = 0; i < 4; i++) {
            codes.verify(PASSWORD_RESET, EMAIL, "000000");
        }

        assertThat(codes.consume(PASSWORD_RESET, EMAIL, "000000")).isEqualTo(VerifyResult.tooManyAttempts());
        assertThat(codes.consume(PASSWORD_RESET, EMAIL, "111111")).isEqualTo(VerifyResult.tooManyAttempts());
        assertThat(redis.hasKey(CODE_KEY)).isFalse();
    }

    @RepeatedTest(20)
    @DisplayName("같은 번호를 동시에 써도 하나만 성공")
    void consume_concurrent() throws Exception {
        codes.issue(PASSWORD_RESET, EMAIL, "111111");

        assertThat(inParallel(8, () -> codes.consume(PASSWORD_RESET, EMAIL, "111111").status()))
                .filteredOn(VerifyResult.Status.MATCHED::equals).hasSize(1);
    }

    @RepeatedTest(20)
    @DisplayName("동시에 요청해도 발급은 하나, 오답은 5회를 넘기지 못한다")
    void concurrent() throws Exception {
        assertThat(inParallel(8, () -> codes.issue(PASSWORD_RESET, EMAIL, "111111")))
                .filteredOn(IssueResult.ISSUED::equals).hasSize(1);
        assertThat(redis.opsForValue().get(DAILY_KEY)).isEqualTo("1");

        List<VerifyResult> results = inParallel(8, () -> codes.verify(PASSWORD_RESET, EMAIL, "000000"));

        assertThat(results).filteredOn(VerifyResult.mismatched()::equals).hasSize(4);
        assertThat(results).filteredOn(VerifyResult.tooManyAttempts()::equals).hasSize(4);
        assertThat(redis.opsForValue().get(FAIL_KEY)).isEqualTo("5");
    }

    @RepeatedTest(20)
    @DisplayName("용도를 바꿔 동시에 요청해도 하루 5회를 넘기지 못한다")
    void concurrent_dailyLimit() throws Exception {
        redis.opsForValue().set(DAILY_KEY, "4", Duration.ofHours(1));
        EmailCodePurpose[] purposes = EmailCodePurpose.values();
        AtomicInteger next = new AtomicInteger();

        List<IssueResult> results = inParallel(purposes.length,
                () -> codes.issue(purposes[next.getAndIncrement()], EMAIL, "111111"));

        assertThat(results).filteredOn(IssueResult.ISSUED::equals).hasSize(1);
        assertThat(results).filteredOn(IssueResult.DAILY_EXCEEDED::equals).hasSize(purposes.length - 1);
        assertThat(redis.keys("verify:*")).hasSize(1);
    }

    @Test
    @DisplayName("Redis에 연결할 수 없으면 통과시키지 않고 503 예외를 던진다")
    void failsClosed() {
        LettuceConnectionFactory broken = connect("localhost", 1);
        try {
            RedisEmailCodeAdapter down = new RedisEmailCodeAdapter(new StringRedisTemplate(broken), Clock.systemUTC());

            assertUnavailable(() -> down.issue(PASSWORD_RESET, EMAIL, "111111"));
            assertUnavailable(() -> down.verify(PASSWORD_RESET, EMAIL, "111111"));
            assertUnavailable(() -> down.consume(PASSWORD_RESET, EMAIL, "111111"));
        } finally {
            broken.destroy();
        }
    }

    private static <T> List<T> inParallel(int count, Callable<T> task) throws Exception {
        CyclicBarrier start = new CyclicBarrier(count);
        try (ExecutorService executor = Executors.newFixedThreadPool(count)) {
            List<Future<T>> futures = IntStream.range(0, count)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return task.call();
                    }))
                    .toList();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private static RedisEmailCodeAdapter adapter(String now) {
        return new RedisEmailCodeAdapter(redis,
                Clock.fixed(OffsetDateTime.parse(now).toInstant(), ZoneId.of("Asia/Seoul")));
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
