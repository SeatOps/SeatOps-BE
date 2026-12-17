package deachanPJ.deachan.domain.auth.infrastructure.token;

import deachanPJ.deachan.domain.auth.domain.model.AuthTokenPolicy;
import deachanPJ.deachan.domain.auth.domain.model.RefreshSession;
import deachanPJ.deachan.domain.auth.domain.repository.TokenPort;
import deachanPJ.deachan.global.security.InvalidTokenException;
import deachanPJ.deachan.global.security.JwtTokenProvider;
import deachanPJ.deachan.global.security.LoginUser;
import deachanPJ.deachan.global.security.RefreshTokenClaims;
import deachanPJ.deachan.global.security.Role;
import deachanPJ.deachan.global.security.TokenFailure;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtTokenAdapter implements TokenPort {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    public String issueAccessToken(Long userId, Role role, Long academyId) {
        return jwtTokenProvider.issueAccessToken(
                new LoginUser(userId, role, academyId), AuthTokenPolicy.ACCESS_TTL);
    }

    @Override
    public String issueSwitchToken(Long superAdminId, Long academyId) {
        return jwtTokenProvider.issueAccessToken(
                new LoginUser(superAdminId, Role.SUPER_ADMIN, academyId), AuthTokenPolicy.SWITCH_TTL);
    }

    @Override
    public String issueRefreshToken(RefreshSession session) {
        return jwtTokenProvider.issueRefreshToken(
                new RefreshTokenClaims(session.userId(), session.sessionId()), AuthTokenPolicy.REFRESH_TTL);
    }

    @Override
    public Optional<RefreshSession> parseRefreshToken(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            return rejected(TokenFailure.MISSING);
        }
        try {
            RefreshTokenClaims claims = jwtTokenProvider.parseRefreshToken(refreshToken);
            return Optional.of(new RefreshSession(claims.userId(), claims.sessionId()));
        } catch (InvalidTokenException e) {
            return rejected(e.getFailure());
        }
    }

    private Optional<RefreshSession> rejected(TokenFailure failure) {
        log.warn("event=auth_refresh_token_rejected reason={}", failure);
        return Optional.empty();
    }
}
