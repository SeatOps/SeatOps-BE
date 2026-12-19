package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.domain.auth.application.usecase.LoginCommand;
import deachanPJ.deachan.domain.auth.application.usecase.LoginResult;
import deachanPJ.deachan.domain.auth.application.usecase.RefreshResult;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.model.LoginEntry;
import deachanPJ.deachan.domain.auth.domain.model.RefreshSession;
import deachanPJ.deachan.domain.auth.domain.model.RotationResult;
import deachanPJ.deachan.domain.auth.domain.repository.LoginAttemptPort;
import deachanPJ.deachan.domain.auth.domain.repository.RefreshSessionPort;
import deachanPJ.deachan.domain.auth.domain.repository.TokenPort;
import deachanPJ.deachan.domain.user.domain.model.SuspendedReason;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.model.UserStatus;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.DomainException;
import deachanPJ.deachan.global.error.ErrorCode;
import deachanPJ.deachan.global.security.Role;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class AuthServiceTest {

    private static final String PASSWORD = "abcd1234";
    private static final RefreshSession SESSION = new RefreshSession(72L, "sid-1");

    @Mock
    UserRepository userRepository;
    @Mock
    AcademyRepository academyRepository;
    @Mock
    TokenPort tokenPort;
    @Mock
    RefreshSessionPort refreshSessionPort;
    @Mock
    LoginAttemptPort loginAttemptPort;

    final PasswordEncoder passwordEncoder = spy(new BCryptPasswordEncoder(4));
    final String passwordHash = passwordEncoder.encode(PASSWORD);
    final SimpleMeterRegistry registry = new SimpleMeterRegistry();

    AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(userRepository, academyRepository, tokenPort, refreshSessionPort,
                loginAttemptPort, passwordEncoder, new AuthMetrics(registry));
        clearInvocations(passwordEncoder);
        lenient().when(academyRepository.findById(7L))
                .thenReturn(Optional.of(new Academy(7L, "시대원 영통", AcademyStatus.ACTIVE)));
    }

    @Test
    @DisplayName("로그인하면 새 세션을 저장하고 실패 횟수를 지운다")
    void login() {
        givenUser(Role.STUDENT, UserStatus.ACTIVE, null);
        given(tokenPort.issueRefreshToken(any())).willReturn("refresh");
        given(tokenPort.issueAccessToken(72L, Role.STUDENT, 7L)).willReturn("access");

        LoginResult first = service.login(command(LoginEntry.STUDENT, PASSWORD));
        service.login(command(LoginEntry.STUDENT, PASSWORD));

        assertThat(first).isEqualTo(new LoginResult("access", "refresh", Role.STUDENT));
        ArgumentCaptor<RefreshSession> sessions = ArgumentCaptor.captor();
        verify(refreshSessionPort, times(2)).replace(sessions.capture(), eq("refresh"));
        assertThat(sessions.getAllValues()).allMatch(session -> session.userId().equals(72L))
                .extracting(RefreshSession::sessionId).doesNotHaveDuplicates();
        verify(loginAttemptPort, times(2)).clearFailures("hong123");
        assertThat(count("auth.login", "success")).isEqualTo(2);
    }

    @ParameterizedTest(name = "{0} 입구 - {1}")
    @CsvSource({"STUDENT,ACADEMY_ADMIN", "STUDENT,SUPER_ADMIN", "ADMIN,STUDENT"})
    @DisplayName("비밀번호가 맞아도 입구와 역할이 다르면 비밀번호가 틀렸을 때와 똑같이 거절하고 실패로 센다")
    void entryMismatch(LoginEntry entry, Role role, CapturedOutput output) {
        givenUser(role, UserStatus.ACTIVE, null);

        DomainException mismatch = rejected(() -> service.login(command(entry, PASSWORD)), AuthErrorCode.LOGIN_FAILED);
        DomainException wrongPassword = rejected(() -> service.login(command(entry, "wrong")), AuthErrorCode.LOGIN_FAILED);

        assertThat(mismatch).hasSameClassAs(wrongPassword).hasMessage(wrongPassword.getMessage());
        assertThat(mismatch.getDetails()).isEqualTo(wrongPassword.getDetails()).isEmpty();
        verify(loginAttemptPort, times(2)).recordFailure("hong123");
        verifyNoInteractions(refreshSessionPort);
        assertThat(output).contains("event=auth_login_failed loginId=hong123 entry=" + entry + " reason=ENTRY_MISMATCH")
                .contains("reason=BAD_CREDENTIALS")
                .doesNotContain(PASSWORD, passwordHash);
    }

    @ParameterizedTest
    @CsvSource({"ACADEMY_ADMIN", "SUPER_ADMIN"})
    @DisplayName("학원 관리자와 슈퍼어드민은 관리자 입구로 들어온다")
    void adminEntry(Role role) {
        givenUser(role, UserStatus.ACTIVE, null);

        assertThat(service.login(command(LoginEntry.ADMIN, PASSWORD)).role()).isEqualTo(role);
    }

    @Test
    @DisplayName("5번째 실패에 잠기고, 잠긴 동안에는 맞는 비밀번호여도 확인하지 않고 거절한다")
    void locksAfterFiveFailures(CapturedOutput output) {
        givenUser(Role.STUDENT, UserStatus.ACTIVE, null);
        given(loginAttemptPort.recordFailure("hong123")).willReturn(false, false, false, false, true);

        for (int i = 0; i < 4; i++) {
            rejected(() -> service.login(command(LoginEntry.STUDENT, "wrong")), AuthErrorCode.LOGIN_FAILED);
        }
        rejected(() -> service.login(command(LoginEntry.STUDENT, "wrong")), AuthErrorCode.LOGIN_LOCKED);

        clearInvocations(passwordEncoder);
        given(loginAttemptPort.isLocked("hong123")).willReturn(true);
        rejected(() -> service.login(command(LoginEntry.STUDENT, PASSWORD)), AuthErrorCode.LOGIN_LOCKED);

        verify(passwordEncoder, never()).matches(any(), any());
        verify(loginAttemptPort, never()).clearFailures(any());
        verifyNoInteractions(refreshSessionPort);
        assertThat(output).contains("event=auth_login_failed loginId=hong123 entry=STUDENT reason=LOCKED");
        assertThat(count("auth.login", "fail")).isEqualTo(4);
        assertThat(count("auth.login", "locked")).isEqualTo(2);
        assertThat(count("auth.login", "success")).isZero();
    }

    @Test
    @DisplayName("대소문자를 바꿔 입력해도 DB가 찾은 같은 계정으로 실패를 센다")
    void countsFailuresPerAccount() {
        given(userRepository.findByLoginId("HONG123"))
                .willReturn(Optional.of(user(Role.STUDENT, UserStatus.ACTIVE, null)));

        rejected(() -> service.login(new LoginCommand("HONG123", "wrong", LoginEntry.STUDENT)), AuthErrorCode.LOGIN_FAILED);

        verify(loginAttemptPort).recordFailure("hong123");
    }

    @Test
    @DisplayName("없는 아이디도 비밀번호를 한 번 확인하고 같은 문구로 거절하며 실패로 센다")
    void unknownLoginId() {
        given(userRepository.findByLoginId("hong123")).willReturn(Optional.empty());

        rejected(() -> service.login(command(LoginEntry.STUDENT, PASSWORD)), AuthErrorCode.LOGIN_FAILED);

        verify(passwordEncoder).matches(eq(PASSWORD), any());
        verify(loginAttemptPort).recordFailure("hong123");
    }

    @Test
    @DisplayName("승인 대기 계정은 비밀번호가 맞을 때만 403 ACCOUNT_PENDING이고, 승인이 취소되면 재발급도 막힌다")
    void pendingAccount() {
        givenUser(Role.STUDENT, UserStatus.PENDING, null);
        givenSessionOwner(user(Role.STUDENT, UserStatus.PENDING, null));

        rejected(() -> service.login(command(LoginEntry.STUDENT, PASSWORD)), AuthErrorCode.ACCOUNT_PENDING);
        rejected(() -> service.login(command(LoginEntry.STUDENT, "wrong")), AuthErrorCode.LOGIN_FAILED);
        rejected(() -> service.refresh("old"), AuthErrorCode.ACCOUNT_PENDING);

        verifyNoInteractions(refreshSessionPort);
    }

    @Test
    @DisplayName("정지된 계정은 비밀번호가 맞을 때만 사유와 함께 403이고 세션을 만들지 않는다")
    void suspendedAccount() {
        givenUser(Role.STUDENT, UserStatus.SUSPENDED, SuspendedReason.LEAVE);

        DomainException e = rejected(
                () -> service.login(command(LoginEntry.STUDENT, PASSWORD)), CommonErrorCode.ACCOUNT_SUSPENDED);
        rejected(() -> service.login(command(LoginEntry.STUDENT, "wrong")), AuthErrorCode.LOGIN_FAILED);

        assertThat(e.getDetails()).isEqualTo(Map.of("suspendedReason", SuspendedReason.LEAVE));
        verifyNoInteractions(refreshSessionPort);
    }

    @Test
    @DisplayName("정지된 학원의 계정은 로그인도 재발급도 403이다")
    void suspendedAcademy() {
        givenUser(Role.ACADEMY_ADMIN, UserStatus.ACTIVE, null);
        givenSessionOwner(user(Role.ACADEMY_ADMIN, UserStatus.ACTIVE, null));
        given(academyRepository.findById(7L))
                .willReturn(Optional.of(new Academy(7L, "시대원 영통", AcademyStatus.SUSPENDED)));

        rejected(() -> service.login(command(LoginEntry.ADMIN, PASSWORD)), CommonErrorCode.ACADEMY_SUSPENDED);
        rejected(() -> service.refresh("old"), CommonErrorCode.ACADEMY_SUSPENDED);

        verifyNoInteractions(refreshSessionPort);
    }

    @Test
    @DisplayName("재발급은 같은 세션의 토큰을 바꾸고 액세스 토큰에 DB의 현재 역할을 담는다")
    void refresh() {
        givenSessionOwner(user(Role.ACADEMY_ADMIN, UserStatus.ACTIVE, null));
        given(tokenPort.issueRefreshToken(SESSION)).willReturn("new");
        given(refreshSessionPort.rotate(SESSION, "old", "new")).willReturn(RotationResult.ROTATED);
        given(tokenPort.issueAccessToken(72L, Role.ACADEMY_ADMIN, 7L)).willReturn("access");

        assertThat(service.refresh("old")).isEqualTo(new RefreshResult("access", "new"));
        assertThat(count("auth.refresh", "rotated")).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"SESSION_MISSING,missing,false", "REUSE_DETECTED,reuse,true"})
    @DisplayName("끊긴 세션이나 이미 쓴 토큰이면 액세스 토큰을 만들지 않고 401이며, 재사용만 보안 이벤트로 남긴다")
    void refreshRejected(RotationResult result, String outcome, boolean reuseLogged, CapturedOutput output) {
        givenSessionOwner(user(Role.STUDENT, UserStatus.ACTIVE, null));
        given(tokenPort.issueRefreshToken(SESSION)).willReturn("new");
        given(refreshSessionPort.rotate(SESSION, "old", "new")).willReturn(result);

        rejected(() -> service.refresh("old"), AuthErrorCode.INVALID_REFRESH_TOKEN);

        verify(tokenPort, never()).issueAccessToken(any(), any(), any());
        assertThat(count("auth.refresh", outcome)).isEqualTo(1);
        assertThat(output.getOut().contains("event=auth_refresh_reuse_detected")).isEqualTo(reuseLogged);
    }

    @Test
    @DisplayName("쓸 수 없는 토큰·탈퇴한 사용자는 401, 정지된 사용자는 403이고 세션을 건드리지 않는다")
    void refreshStopsBeforeRotation() {
        given(tokenPort.parseRefreshToken(null)).willReturn(Optional.empty());
        given(tokenPort.parseRefreshToken("old")).willReturn(Optional.of(SESSION));
        given(userRepository.findById(72L)).willReturn(
                Optional.empty(),
                Optional.of(user(Role.STUDENT, UserStatus.SUSPENDED, SuspendedReason.RESTRICTED)));

        rejected(() -> service.refresh(null), AuthErrorCode.INVALID_REFRESH_TOKEN);
        rejected(() -> service.refresh("old"), AuthErrorCode.INVALID_REFRESH_TOKEN);
        rejected(() -> service.refresh("old"), CommonErrorCode.ACCOUNT_SUSPENDED);

        verifyNoInteractions(refreshSessionPort);
    }

    @Test
    @DisplayName("로그아웃은 그 세션만 끊고, 쓸 수 없는 토큰이면 조용히 끝난다")
    void logout() {
        given(tokenPort.parseRefreshToken("old")).willReturn(Optional.of(SESSION));
        given(tokenPort.parseRefreshToken("broken")).willReturn(Optional.empty());

        service.logout("old");
        service.logout("broken");
        service.logout(null);
        service.logout("");

        verify(refreshSessionPort).revoke(SESSION, "old");
        verifyNoMoreInteractions(refreshSessionPort);
    }

    private void givenUser(Role role, UserStatus status, SuspendedReason reason) {
        given(userRepository.findByLoginId("hong123")).willReturn(Optional.of(user(role, status, reason)));
    }

    private void givenSessionOwner(User user) {
        given(tokenPort.parseRefreshToken("old")).willReturn(Optional.of(SESSION));
        given(userRepository.findById(72L)).willReturn(Optional.of(user));
    }

    private User user(Role role, UserStatus status, SuspendedReason reason) {
        Long academyId = role == Role.SUPER_ADMIN ? null : 7L;
        return User.reconstruct(
                72L, academyId, role, status, reason, "hong123", passwordHash, "홍길동", "hong@example.com");
    }

    private LoginCommand command(LoginEntry entry, String password) {
        return new LoginCommand("hong123", password, entry);
    }

    private DomainException rejected(ThrowingCallable call, ErrorCode expected) {
        DomainException e = catchThrowableOfType(DomainException.class, call);
        assertThat(e).isNotNull();
        assertThat(e.getErrorCode()).isEqualTo(expected);
        return e;
    }

    private double count(String name, String outcome) {
        return registry.get(name).tag("outcome", outcome).counter().count();
    }
}
