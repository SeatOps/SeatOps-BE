package deachanPJ.deachan.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * 서명 키와 jjwt를 다루는 유일한 클래스. 토큰 수명은 부르는 쪽(auth 도메인)이 정한다.
 * 액세스: sub(userId), role, academyId(없을 수 있음), typ=access, iat, exp
 * 리프레시: sub(userId), sid(로그인한 기기), jti, typ=refresh, iat, exp
 */
@Component
public class JwtTokenProvider {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_ACADEMY_ID = "academyId";
    public static final String CLAIM_TYPE = "typ";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";
    public static final String CLAIM_SESSION_ID = "sid";

    private final SecretKey secretKey;
    private final Clock clock;

    public JwtTokenProvider(@Value("${app.jwt.secret-key}") String secretKey, Clock clock) {
        this.secretKey = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    public String issueAccessToken(LoginUser user, Duration ttl) {
        JwtBuilder builder = Jwts.builder()
                .subject(String.valueOf(user.userId()))
                .claim(CLAIM_ROLE, user.role().name())
                .claim(CLAIM_TYPE, TYPE_ACCESS);
        if (user.academyId() != null) {
            builder.claim(CLAIM_ACADEMY_ID, user.academyId());
        }
        return sign(builder, ttl);
    }

    public String issueRefreshToken(RefreshTokenClaims claims, Duration ttl) {
        return sign(Jwts.builder()
                .subject(String.valueOf(claims.userId()))
                // iat는 초 단위라, jti가 없으면 같은 초에 재발급한 토큰이 이전 토큰과 똑같아져 재사용을 알아낼 수 없다
                .id(UUID.randomUUID().toString())
                .claim(CLAIM_SESSION_ID, claims.sessionId())
                .claim(CLAIM_TYPE, TYPE_REFRESH), ttl);
    }

    private String sign(JwtBuilder builder, Duration ttl) {
        Instant now = clock.instant();
        return builder
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(secretKey)
                .compact();
    }

    /** @throws InvalidTokenException 서명·만료·종류·클레임 중 하나라도 맞지 않을 때 */
    public LoginUser parseAccessToken(String token) {
        Claims claims = parse(token);
        try {
            requireType(claims, TYPE_ACCESS);
            return toLoginUser(claims);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException(TokenFailure.INVALID_CLAIMS);
        }
    }

    /** @throws InvalidTokenException 서명·만료·종류·클레임 중 하나라도 맞지 않을 때 */
    public RefreshTokenClaims parseRefreshToken(String token) {
        Claims claims = parse(token);
        try {
            requireType(claims, TYPE_REFRESH);
            String sessionId = claims.get(CLAIM_SESSION_ID, String.class);
            if (sessionId == null || claims.getExpiration() == null) {
                throw new InvalidTokenException(TokenFailure.INVALID_CLAIMS);
            }
            return new RefreshTokenClaims(Long.valueOf(claims.getSubject()), sessionId);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException(TokenFailure.INVALID_CLAIMS);
        }
    }

    private void requireType(Claims claims, String type) {
        if (!type.equals(claims.get(CLAIM_TYPE, String.class))) {
            throw new InvalidTokenException(TokenFailure.WRONG_TYPE);
        }
    }

    private Claims parse(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(secretKey)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            throw new InvalidTokenException(TokenFailure.EXPIRED);
        } catch (SignatureException e) {
            throw new InvalidTokenException(TokenFailure.INVALID_SIGNATURE);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException(TokenFailure.MALFORMED);
        }
    }

    private LoginUser toLoginUser(Claims claims) {
        String roleName = claims.get(CLAIM_ROLE, String.class);
        // exp가 없으면 영원히 쓸 수 있는 토큰이 된다
        if (roleName == null || claims.getExpiration() == null) {
            throw new InvalidTokenException(TokenFailure.INVALID_CLAIMS);
        }
        // sub가 없거나 숫자가 아닐 때, 모르는 역할일 때는 IllegalArgumentException이 난다
        Long userId = Long.valueOf(claims.getSubject());
        Role role = Role.valueOf(roleName);
        Long academyId = claims.get(CLAIM_ACADEMY_ID, Long.class);
        if (role != Role.SUPER_ADMIN && academyId == null) {
            // 학원 사용자에게 academyId가 없으면 격리 검사를 할 수 없다
            throw new InvalidTokenException(TokenFailure.INVALID_CLAIMS);
        }
        return new LoginUser(userId, role, academyId);
    }
}
