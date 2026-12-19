package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.domain.auth.application.usecase.AuthUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.LoginCommand;
import deachanPJ.deachan.domain.auth.application.usecase.LoginResult;
import deachanPJ.deachan.domain.auth.application.usecase.RefreshResult;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.exception.LoginLockedException;
import deachanPJ.deachan.domain.auth.domain.model.RefreshSession;
import deachanPJ.deachan.domain.auth.domain.model.RotationResult;
import deachanPJ.deachan.domain.auth.domain.repository.LoginAttemptPort;
import deachanPJ.deachan.domain.auth.domain.repository.RefreshSessionPort;
import deachanPJ.deachan.domain.auth.domain.repository.TokenPort;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ForbiddenException;
import deachanPJ.deachan.global.error.UnauthorizedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** DB는 짧은 조회만 하고 비밀번호 확인·Redis가 오래 걸리므로, 커넥션을 붙잡지 않게 @Transactional을 쓰지 않는다. */
@Slf4j
@Service
public class AuthService implements AuthUseCase {

    private enum LoginFailure { BAD_CREDENTIALS, LOCKED, ENTRY_MISMATCH }

    private final UserRepository userRepository;
    private final AcademyRepository academyRepository;
    private final TokenPort tokenPort;
    private final RefreshSessionPort refreshSessionPort;
    private final LoginAttemptPort loginAttemptPort;
    private final PasswordEncoder passwordEncoder;
    private final AuthMetrics metrics;
    private final String unknownUserHash;

    public AuthService(
            UserRepository userRepository, AcademyRepository academyRepository, TokenPort tokenPort,
            RefreshSessionPort refreshSessionPort, LoginAttemptPort loginAttemptPort,
            PasswordEncoder passwordEncoder, AuthMetrics metrics) {
        this.userRepository = userRepository;
        this.academyRepository = academyRepository;
        this.tokenPort = tokenPort;
        this.refreshSessionPort = refreshSessionPort;
        this.loginAttemptPort = loginAttemptPort;
        this.passwordEncoder = passwordEncoder;
        this.metrics = metrics;
        this.unknownUserHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Override
    public LoginResult login(LoginCommand command) {
        User user = userRepository.findByLoginId(command.loginId()).orElse(null);
        String attemptId = attemptId(user, command.loginId());

        if (loginAttemptPort.isLocked(attemptId)) {
            logFailure(command, LoginFailure.LOCKED);
            throw locked();
        }
        LoginFailure failure = verify(user, command);
        if (failure != null) {
            logFailure(command, failure);
            if (loginAttemptPort.recordFailure(attemptId)) {
                throw locked();
            }
            metrics.loginFailed();
            throw new UnauthorizedException(AuthErrorCode.LOGIN_FAILED);
        }
        try {
            requireUsable(user);
        } catch (ForbiddenException e) {
            metrics.loginFailed();
            throw e;
        }

        loginAttemptPort.clearFailures(attemptId);
        RefreshSession session = new RefreshSession(user.getId(), UUID.randomUUID().toString());
        String refreshToken = tokenPort.issueRefreshToken(session);
        refreshSessionPort.replace(session, refreshToken);
        metrics.loginSucceeded();
        log.info("event=auth_login_succeeded loginUserId={} role={}", user.getId(), user.getRole());
        return new LoginResult(issueAccessToken(user), refreshToken, user.getRole());
    }

    @Override
    public RefreshResult refresh(String refreshToken) {
        RefreshSession session = tokenPort.parseRefreshToken(refreshToken)
                .orElseThrow(this::invalidRefreshToken);
        User user = userRepository.findById(session.userId())
                .orElseThrow(this::invalidRefreshToken);
        requireUsable(user);

        String nextToken = tokenPort.issueRefreshToken(session);
        RotationResult result = refreshSessionPort.rotate(session, refreshToken, nextToken);
        metrics.refreshed(result);
        if (result == RotationResult.REUSE_DETECTED) {
            log.warn("event=auth_refresh_reuse_detected sessionUserId={}", session.userId());
        }
        if (result != RotationResult.ROTATED) {
            throw invalidRefreshToken();
        }
        return new RefreshResult(issueAccessToken(user), nextToken);
    }

    @Override
    public void logout(String refreshToken) {
        tokenPort.parseRefreshToken(refreshToken).ifPresent(session -> refreshSessionPort.revoke(session, refreshToken));
    }

    /**
     * 실패 횟수를 세는 기준. DB는 대소문자·악센트를 구분하지 않고 같은 계정을 찾으므로, 입력값 그대로 세면
     * 표기만 바꿔 가며 5회 제한을 피할 수 있다.
     */
    private String attemptId(User user, String inputLoginId) {
        return (user == null ? inputLoginId : user.getLoginId()).toLowerCase(Locale.ROOT);
    }

    /** @return 통과면 null */
    private LoginFailure verify(User user, LoginCommand command) {
        // 없는 아이디도 같은 시간을 쓴다. 바로 거절하면 응답 속도로 아이디가 있는지 알 수 있다
        String hash = user == null ? unknownUserHash : user.getPasswordHash();
        boolean matches = passwordEncoder.matches(command.password(), hash);
        if (user == null || !matches) {
            return LoginFailure.BAD_CREDENTIALS;
        }
        return command.entry().accepts(user.getRole()) ? null : LoginFailure.ENTRY_MISMATCH;
    }

    /** 로그인에서는 비밀번호와 입구가 맞은 뒤에만 부른다. 계정 상태를 본인에게만 알려 주기 위해서다. */
    private void requireUsable(User user) {
        if (user.isPending()) {
            throw new ForbiddenException(AuthErrorCode.ACCOUNT_PENDING);
        }
        if (user.isSuspended()) {
            Map<String, Object> details = user.getSuspendedReason() == null
                    ? Map.of()
                    : Map.of("suspendedReason", user.getSuspendedReason());
            throw new ForbiddenException(CommonErrorCode.ACCOUNT_SUSPENDED, "이용이 정지된 계정입니다", details);
        }
        if (user.getAcademyId() != null
                && academyRepository.findById(user.getAcademyId()).filter(Academy::isSuspended).isPresent()) {
            throw new ForbiddenException(CommonErrorCode.ACADEMY_SUSPENDED, "이용이 중지된 학원입니다", Map.of());
        }
    }

    private String issueAccessToken(User user) {
        return tokenPort.issueAccessToken(user.getId(), user.getRole(), user.getAcademyId());
    }

    private LoginLockedException locked() {
        metrics.loginLocked();
        return new LoginLockedException();
    }

    private UnauthorizedException invalidRefreshToken() {
        return new UnauthorizedException(AuthErrorCode.INVALID_REFRESH_TOKEN);
    }

    private void logFailure(LoginCommand command, LoginFailure reason) {
        log.warn("event=auth_login_failed loginId={} entry={} reason={}", command.loginId(), command.entry(), reason);
    }
}
