package deachanPJ.deachan.support;

import deachanPJ.deachan.global.security.Role;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** 테스트 전용 토큰 발급기. 운영 발급 코드와 따로 두어 클레임 약속이 바뀌면 테스트가 알아채게 한다. */
public class TestTokenIssuer {

    private final String secretKey;

    public TestTokenIssuer(String secretKey) {
        this.secretKey = secretKey;
    }

    public String superAdmin(long userId) {
        return access(userId, Role.SUPER_ADMIN, null);
    }

    public String switchedSuperAdmin(long userId, long academyId) {
        return access(userId, Role.SUPER_ADMIN, academyId);
    }

    public String academyAdmin(long userId, long academyId) {
        return access(userId, Role.ACADEMY_ADMIN, academyId);
    }

    public String student(long userId, long academyId) {
        return access(userId, Role.STUDENT, academyId);
    }

    public String access(long userId, Role role, Long academyId) {
        return sign(builder(Instant.now())
                .subject(String.valueOf(userId))
                .claim("role", role.name())
                .claim("academyId", academyId)
                .claim("typ", "access"));
    }

    /** 1시간짜리 빈 토큰. 클레임을 일부러 빼거나 틀리게 넣을 때 쓴다. */
    public JwtBuilder builder(Instant issuedAt) {
        return Jwts.builder()
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(Duration.ofHours(1))));
    }

    public String sign(JwtBuilder builder) {
        return builder.signWith(Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8))).compact();
    }
}
