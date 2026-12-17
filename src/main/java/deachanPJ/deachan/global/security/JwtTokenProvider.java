package deachanPJ.deachan.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Date;

/**
 * 서명 키와 jjwt를 다루는 유일한 클래스. 지금은 액세스 토큰 검증만 하고, 발급은 인증 작업 때 여기에 더한다.
 * 클레임: sub(userId), role, academyId(없을 수 있음), typ(access|refresh), iat, exp
 */
@Component
public class JwtTokenProvider {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_ACADEMY_ID = "academyId";
    public static final String CLAIM_TYPE = "typ";
    public static final String TYPE_ACCESS = "access";

    private final SecretKey secretKey;
    private final Clock clock;

    public JwtTokenProvider(@Value("${app.jwt.secret-key}") String secretKey, Clock clock) {
        this.secretKey = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }

    /** @throws InvalidTokenException 서명·만료·종류·클레임 중 하나라도 맞지 않을 때 */
    public LoginUser parseAccessToken(String token) {
        Claims claims = parse(token);
        try {
            if (!TYPE_ACCESS.equals(claims.get(CLAIM_TYPE, String.class))) {
                throw new InvalidTokenException(TokenFailure.WRONG_TYPE);
            }
            return toLoginUser(claims);
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidTokenException(TokenFailure.INVALID_CLAIMS);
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
