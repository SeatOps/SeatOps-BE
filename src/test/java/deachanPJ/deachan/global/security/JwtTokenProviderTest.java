package deachanPJ.deachan.global.security;

import deachanPJ.deachan.support.TestTokenIssuer;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    private static final String SECRET = "unit-test-jwt-secret-key-0123456789-abcdef";
    private static final Instant NOW = Instant.parse("2026-12-17T01:00:00Z");
    private static final TestTokenIssuer TOKENS = new TestTokenIssuer(SECRET);

    private final JwtTokenProvider provider = providerAt(NOW);

    @Test
    @DisplayName("액세스 토큰에서 userId·역할·학원을 꺼낸다")
    void parsesAccessToken() {
        assertThat(provider.parseAccessToken(TOKENS.sign(validClaims())))
                .isEqualTo(new LoginUser(3L, Role.ACADEMY_ADMIN, 7L));
    }

    @Test
    @DisplayName("슈퍼어드민은 academyId 없이도 유효하다")
    void superAdminWithoutAcademy() {
        String token = TOKENS.sign(validClaims().claim("role", "SUPER_ADMIN").claim("academyId", null));

        LoginUser user = provider.parseAccessToken(token);

        assertThat(user).isEqualTo(new LoginUser(3L, Role.SUPER_ADMIN, null));
        assertThat(user.isSwitched()).isFalse();
    }

    @Test
    @DisplayName("발급한 액세스 토큰은 정한 수명 동안만 쓸 수 있고 리프레시 토큰으로는 쓸 수 없다")
    void issuesAccessToken() {
        LoginUser admin = new LoginUser(3L, Role.ACADEMY_ADMIN, 7L);
        LoginUser superAdmin = new LoginUser(1L, Role.SUPER_ADMIN, null);
        String token = provider.issueAccessToken(admin, Duration.ofHours(1));

        assertThat(provider.parseAccessToken(token)).isEqualTo(admin);
        assertThat(provider.parseAccessToken(provider.issueAccessToken(superAdmin, Duration.ofHours(1))))
                .isEqualTo(superAdmin);
        assertRejected(providerAt(NOW.plus(Duration.ofMinutes(61))), token, TokenFailure.EXPIRED);
        assertThatThrownBy(() -> provider.parseRefreshToken(token))
                .isInstanceOfSatisfying(InvalidTokenException.class,
                        e -> assertThat(e.getFailure()).isEqualTo(TokenFailure.WRONG_TYPE));
    }

    @Test
    @DisplayName("리프레시 토큰은 같은 순간에 두 번 발급해도 서로 다르고 액세스 토큰으로는 쓸 수 없다")
    void issuesRefreshToken() {
        RefreshTokenClaims claims = new RefreshTokenClaims(3L, "sid-1");
        String first = provider.issueRefreshToken(claims, Duration.ofDays(14));
        String second = provider.issueRefreshToken(claims, Duration.ofDays(14));

        assertThat(first).isNotEqualTo(second);
        assertThat(provider.parseRefreshToken(first)).isEqualTo(claims);
        assertRejected(provider, first, TokenFailure.WRONG_TYPE);
        assertThatThrownBy(() -> providerAt(NOW.plus(Duration.ofDays(15))).parseRefreshToken(first))
                .isInstanceOfSatisfying(InvalidTokenException.class,
                        e -> assertThat(e.getFailure()).isEqualTo(TokenFailure.EXPIRED));
    }

    @Test
    @DisplayName("sid나 만료가 없는 리프레시 토큰은 거부한다")
    void rejectsIncompleteRefreshToken() {
        String withoutSession = TOKENS.sign(TOKENS.builder(NOW).subject("3").claim("typ", "refresh"));
        String withoutExpiration = TOKENS.sign(
                Jwts.builder().subject("3").claim("typ", "refresh").claim("sid", "sid-1"));

        for (String token : new String[]{withoutSession, withoutExpiration}) {
            assertThatThrownBy(() -> provider.parseRefreshToken(token))
                    .isInstanceOfSatisfying(InvalidTokenException.class,
                            e -> assertThat(e.getFailure()).isEqualTo(TokenFailure.INVALID_CLAIMS));
        }
    }

    @Test
    @DisplayName("만료 시각 직전까지는 유효하고 지나면 거부한다")
    void expires() {
        String token = TOKENS.sign(validClaims());

        assertThat(providerAt(NOW.plus(Duration.ofMinutes(59))).parseAccessToken(token).userId()).isEqualTo(3L);
        assertRejected(providerAt(NOW.plus(Duration.ofMinutes(61))), token, TokenFailure.EXPIRED);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidTokens")
    @DisplayName("쓸 수 없는 토큰은 이유와 함께 거부한다")
    void rejects(String description, String token, TokenFailure expected) {
        assertRejected(provider, token, expected);
    }

    static Stream<Arguments> invalidTokens() {
        return Stream.of(
                Arguments.of("리프레시 토큰", TOKENS.sign(validClaims().claim("typ", "refresh")), TokenFailure.WRONG_TYPE),
                Arguments.of("typ 없음", TOKENS.sign(validClaims().claim("typ", null)), TokenFailure.WRONG_TYPE),
                Arguments.of("다른 키로 서명", new TestTokenIssuer("another-secret-key-0123456789-abcdefgh").sign(validClaims()),
                        TokenFailure.INVALID_SIGNATURE),
                Arguments.of("서명 없음(alg none)", validClaims().compact(), TokenFailure.MALFORMED),
                Arguments.of("JWT가 아님", "not-a-jwt", TokenFailure.MALFORMED),
                Arguments.of("exp 없음", TOKENS.sign(validClaims().expiration(null)), TokenFailure.INVALID_CLAIMS),
                Arguments.of("sub 없음", TOKENS.sign(validClaims().subject(null)), TokenFailure.INVALID_CLAIMS),
                Arguments.of("sub가 숫자가 아님", TOKENS.sign(validClaims().subject("abc")), TokenFailure.INVALID_CLAIMS),
                Arguments.of("role 없음", TOKENS.sign(validClaims().claim("role", null)), TokenFailure.INVALID_CLAIMS),
                Arguments.of("모르는 role", TOKENS.sign(validClaims().claim("role", "ADMIN")), TokenFailure.INVALID_CLAIMS),
                Arguments.of("학원 사용자인데 academyId 없음", TOKENS.sign(validClaims().claim("academyId", null)),
                        TokenFailure.INVALID_CLAIMS),
                Arguments.of("academyId가 숫자가 아님", TOKENS.sign(validClaims().claim("academyId", "seven")),
                        TokenFailure.INVALID_CLAIMS));
    }

    private static JwtBuilder validClaims() {
        return Jwts.builder()
                .issuedAt(Date.from(NOW))
                .expiration(Date.from(NOW.plus(Duration.ofHours(1))))
                .subject("3")
                .claim("role", "ACADEMY_ADMIN")
                .claim("academyId", 7)
                .claim("typ", "access");
    }

    private static JwtTokenProvider providerAt(Instant now) {
        return new JwtTokenProvider(SECRET, Clock.fixed(now, ZoneOffset.UTC));
    }

    private void assertRejected(JwtTokenProvider provider, String token, TokenFailure expected) {
        assertThatThrownBy(() -> provider.parseAccessToken(token))
                .isInstanceOfSatisfying(InvalidTokenException.class,
                        e -> assertThat(e.getFailure()).isEqualTo(expected));
    }
}
