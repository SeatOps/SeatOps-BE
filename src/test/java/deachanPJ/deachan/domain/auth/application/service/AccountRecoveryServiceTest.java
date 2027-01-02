package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.auth.application.usecase.FoundAccount;
import deachanPJ.deachan.domain.auth.application.usecase.ResetPasswordCommand;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.model.VerifyResult;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodePort;
import deachanPJ.deachan.domain.auth.domain.repository.LoginAttemptPort;
import deachanPJ.deachan.domain.auth.domain.repository.RefreshSessionPort;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.model.UserStatus;
import deachanPJ.deachan.domain.user.domain.repository.AcademyReader;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.error.DomainException;
import deachanPJ.deachan.global.error.ErrorCode;
import deachanPJ.deachan.global.error.ServiceUnavailableException;
import deachanPJ.deachan.global.security.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.FIND_LOGIN_ID;
import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.PASSWORD_RESET;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AccountRecoveryServiceTest {

    private static final String EMAIL = "hong@example.com";
    private static final String CODE = "482913";

    private final EmailCodePort codes = mock(EmailCodePort.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AcademyReader academies = mock(AcademyReader.class);
    private final RefreshSessionPort sessions = mock(RefreshSessionPort.class);
    private final LoginAttemptPort loginAttempts = mock(LoginAttemptPort.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AccountRecoveryService service =
            new AccountRecoveryService(codes, users, academies, sessions, loginAttempts, encoder);

    @BeforeEach
    void matched() {
        when(codes.consume(any(), anyString(), anyString())).thenReturn(VerifyResult.matched(100));
        when(codes.verify(any(), anyString(), anyString())).thenReturn(VerifyResult.matched(100));
        when(encoder.encode("newpass123")).thenReturn("new-hash");
        when(users.updatePassword(7L, 72L, "new-hash")).thenReturn(true);
    }

    @Test
    @DisplayName("학생·원장 계정만 계정 ID순으로 학원 이름과 함께 보여준다")
    void find_listsMembers() {
        when(users.findAllByEmail(EMAIL)).thenReturn(List.of(
                user(9L, 8L, Role.ACADEMY_ADMIN, "Boss", "Hong@Example.com"),
                user(1L, null, Role.SUPER_ADMIN, "root", EMAIL),
                user(5L, 7L, Role.STUDENT, "hong123", EMAIL),
                user(6L, 7L, Role.STUDENT, "umlaut", "höng@example.com")));
        when(academies.getName(7L)).thenReturn("영통");
        when(academies.getName(8L)).thenReturn("수원");

        assertThat(service.findLoginIds(EMAIL, CODE))
                .containsExactly(new FoundAccount("hong123", "영통"), new FoundAccount("Boss", "수원"));
        verify(codes).consume(FIND_LOGIN_ID, EMAIL, CODE);
        verify(codes, never()).verify(any(), anyString(), anyString());
    }

    @Test
    @DisplayName("회원이 없으면 번호를 지우지 않고 404")
    void find_noMember_keepsCode() {
        when(users.findAllByEmail(EMAIL)).thenReturn(List.of());

        assertFails(() -> service.findLoginIds(EMAIL, CODE), AuthErrorCode.MEMBER_NOT_FOUND);
        verify(codes, never()).consume(any(), anyString(), anyString());
    }

    @Test
    @DisplayName("번호가 틀리거나 초과면 회원 여부보다 번호 오류가 먼저")
    void wrongCode_beforeMemberCheck() {
        when(users.findByUsername(anyString())).thenReturn(Optional.empty());
        when(codes.verify(any(), anyString(), anyString())).thenReturn(VerifyResult.mismatched());
        assertFails(() -> service.resetPassword(command("hong123")), AuthErrorCode.INVALID_EMAIL_CODE);

        when(codes.verify(any(), anyString(), anyString())).thenReturn(VerifyResult.tooManyAttempts());
        assertFails(() -> service.findLoginIds(EMAIL, CODE), AuthErrorCode.TOO_MANY_ATTEMPTS);
    }

    @Test
    @DisplayName("번호가 틀리면 아무것도 바꾸지 않는다")
    void reset_wrongCode_changesNothing() {
        found(user(72L, 7L, Role.STUDENT, "Hong123", EMAIL));
        when(codes.consume(any(), anyString(), anyString())).thenReturn(VerifyResult.mismatched());

        assertFails(() -> service.resetPassword(command("hong123")), AuthErrorCode.INVALID_EMAIL_CODE);
        verifyNoInteractions(sessions, loginAttempts);
        verify(users, never()).updatePassword(any(), any(), anyString());
    }

    @Test
    @DisplayName("번호 소모 → 세션 삭제 → 잠금 해제 → 비밀번호 변경 순서")
    void reset_inOrder() {
        found(user(72L, 7L, Role.STUDENT, "Hong123", EMAIL));

        service.resetPassword(command("hong123"));

        InOrder order = inOrder(codes, sessions, loginAttempts, users);
        order.verify(codes).consume(PASSWORD_RESET, EMAIL, CODE);
        order.verify(sessions).revokeAll(List.of(72L));
        order.verify(loginAttempts).unlock("hong123");
        order.verify(users).updatePassword(7L, 72L, "new-hash");
    }

    @Test
    @DisplayName("세션을 지우지 못하면 비밀번호를 바꾸지 않는다")
    void reset_sessionFailure_keepsPassword() {
        found(user(72L, 7L, Role.STUDENT, "hong123", EMAIL));
        doThrow(new ServiceUnavailableException(AuthErrorCode.AUTH_UNAVAILABLE, new IllegalStateException()))
                .when(sessions).revokeAll(any());

        assertThatThrownBy(() -> service.resetPassword(command("hong123")))
                .isInstanceOf(ServiceUnavailableException.class);
        verify(users, never()).updatePassword(any(), any(), anyString());
    }

    @Test
    @DisplayName("슈퍼어드민·이메일 불일치·그사이 탈퇴는 404")
    void reset_notMember() {
        for (User user : List.of(
                user(1L, null, Role.SUPER_ADMIN, "hong123", EMAIL),
                user(72L, 7L, Role.STUDENT, "hong123", "other@example.com"))) {
            found(user);
            assertFails(() -> service.resetPassword(command("hong123")), AuthErrorCode.MEMBER_NOT_FOUND);
        }
        verify(codes, never()).consume(any(), anyString(), anyString());

        found(user(72L, 7L, Role.STUDENT, "hong123", EMAIL));
        when(users.updatePassword(7L, 72L, "new-hash")).thenReturn(false);
        assertFails(() -> service.resetPassword(command("hong123")), AuthErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("승인 대기·정지 원장도 이메일 대소문자만 다르면 재설정")
    void reset_anyStatus() {
        for (UserStatus status : List.of(UserStatus.PENDING, UserStatus.SUSPENDED)) {
            found(User.reconstruct(72L, 7L, Role.ACADEMY_ADMIN, status, null, "hong123", "hash", "홍길동",
                    "HONG@example.com"));

            service.resetPassword(command("hong123"));
        }

        verify(users, times(2)).updatePassword(7L, 72L, "new-hash");
    }

    @Test
    @DisplayName("없는 아이디·악센트만 다른 이메일은 번호를 남기고 404")
    void reset_unknown_keepsCode() {
        when(users.findByUsername("hong123"))
                .thenReturn(Optional.empty(), Optional.of(user(72L, 7L, Role.STUDENT, "hong123", "höng@example.com")));

        assertFails(() -> service.resetPassword(command("hong123")), AuthErrorCode.MEMBER_NOT_FOUND);
        assertFails(() -> service.resetPassword(command("hong123")), AuthErrorCode.MEMBER_NOT_FOUND);
        verify(codes, never()).consume(any(), anyString(), anyString());
    }

    @Test
    @DisplayName("잠금을 풀지 못하면 비밀번호를 바꾸지 않는다")
    void reset_unlockFailure_keepsPassword() {
        found(user(72L, 7L, Role.STUDENT, "hong123", EMAIL));
        doThrow(new ServiceUnavailableException(AuthErrorCode.AUTH_UNAVAILABLE, new IllegalStateException()))
                .when(loginAttempts).unlock(anyString());

        assertThatThrownBy(() -> service.resetPassword(command("hong123")))
                .isInstanceOf(ServiceUnavailableException.class);
        verify(users, never()).updatePassword(any(), any(), anyString());
    }

    private void found(User user) {
        when(users.findByUsername("hong123")).thenReturn(Optional.of(user));
    }

    private static ResetPasswordCommand command(String username) {
        return new ResetPasswordCommand(username, EMAIL, CODE, "newpass123");
    }

    private static User user(Long id, Long academyId, Role role, String username, String email) {
        return User.reconstruct(id, academyId, role, UserStatus.ACTIVE, null, username, "hash", "홍길동", email);
    }

    private static void assertFails(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
