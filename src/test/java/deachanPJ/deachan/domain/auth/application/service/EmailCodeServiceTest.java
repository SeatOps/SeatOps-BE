package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.auth.application.usecase.EmailCodeIssuedEvent;
import deachanPJ.deachan.domain.auth.application.usecase.SendEmailCodeCommand;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.domain.auth.domain.model.IssueResult;
import deachanPJ.deachan.domain.auth.domain.model.VerifyResult;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodePort;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.model.UserStatus;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.error.DomainException;
import deachanPJ.deachan.global.error.InvalidField;
import deachanPJ.deachan.global.security.AccountStatusRepository;
import deachanPJ.deachan.global.security.AccountStatusRepository.AccountStatus;
import deachanPJ.deachan.global.security.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.CHANGE_EMAIL;
import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.FIND_LOGIN_ID;
import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.PASSWORD_RESET;
import static deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose.SIGNUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class EmailCodeServiceTest {

    private static final String EMAIL = "hong@example.com";

    private final EmailCodePort codes = mock(EmailCodePort.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AccountStatusRepository accountStatuses = mock(AccountStatusRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final EmailCodeService service = new EmailCodeService(codes, users, accountStatuses, events);

    @BeforeEach
    void issued() {
        when(codes.issue(any(), anyString(), anyString())).thenReturn(IssueResult.ISSUED);
        when(accountStatuses.findStatus(72L, 7L)).thenReturn(Optional.of(new AccountStatus(false, false)));
    }

    @Test
    @DisplayName("아이디 찾기는 여러 학원 계정이 있어도 저장된 주소로 1통만 보낸다")
    void find_sendsOnceToStoredAddress() {
        when(users.findAllByEmail(EMAIL)).thenReturn(List.of(
                user(Role.STUDENT, 7L, "Hong@Example.com"), user(Role.ACADEMY_ADMIN, 8L, EMAIL)));

        service.send(open(FIND_LOGIN_ID, null));

        EmailCodeIssuedEvent event = published();
        assertThat(event.email()).isEqualTo("Hong@Example.com");
        assertThat(event.academyId()).isNull();
        assertThat(event.code()).matches("\\d{6}");
        verify(codes).issue(FIND_LOGIN_ID, "Hong@Example.com", event.code());
    }

    @Test
    @DisplayName("대상 계정이 없으면 일치할 수 없는 값을 저장하고 메일을 보내지 않는다")
    void find_noMail_storesDash() {
        for (List<User> found : List.of(List.<User>of(),
                List.of(user(Role.STUDENT, 7L, "höng@example.com")),
                List.of(user(Role.SUPER_ADMIN, null, EMAIL)))) {
            reset(codes);
            when(codes.issue(any(), anyString(), anyString())).thenReturn(IssueResult.ISSUED);
            when(users.findAllByEmail(EMAIL)).thenReturn(found);

            service.send(open(FIND_LOGIN_ID, null));

            verify(codes).issue(FIND_LOGIN_ID, EMAIL, "-");
        }
        verifyNoInteractions(events);
    }

    @Test
    void find_skipsFilteredAccounts() {
        when(users.findAllByEmail(EMAIL)).thenReturn(List.of(
                user(Role.SUPER_ADMIN, null, EMAIL), user(Role.STUDENT, 7L, "höng@example.com"),
                user(Role.STUDENT, 8L, "HONG@example.com")));

        service.send(open(FIND_LOGIN_ID, null));

        assertThat(published().email()).isEqualTo("HONG@example.com");
    }

    @Test
    void reset_comparesEmailIgnoringCaseOnly() {
        when(users.findByUsername("hong123")).thenReturn(Optional.of(user(Role.STUDENT, 7L, "höng@example.com")));
        service.send(open(PASSWORD_RESET, "hong123"));
        verify(codes).issue(PASSWORD_RESET, EMAIL, "-");
        verifyNoInteractions(events);

        when(users.findByUsername("hong123")).thenReturn(Optional.of(user(Role.STUDENT, 7L, "Hong@Example.com")));
        service.send(open(PASSWORD_RESET, "hong123"));
        assertThat(published().email()).isEqualTo("Hong@Example.com");
    }

    @Test
    @DisplayName("비회원도 회원과 같은 429를 받는다")
    void send_limits_sameForNonMember() {
        when(codes.issue(any(), anyString(), anyString())).thenReturn(IssueResult.TOO_SOON);
        assertCode(() -> service.send(open(FIND_LOGIN_ID, null)), "TOO_MANY_REQUESTS");
        when(codes.issue(any(), anyString(), anyString())).thenReturn(IssueResult.DAILY_EXCEEDED);
        assertCode(() -> service.send(open(FIND_LOGIN_ID, null)), "DAILY_LIMIT_EXCEEDED");
    }

    @Test
    @DisplayName("비밀번호 재설정은 학생·원장에게 학원 정보와 함께 보낸다")
    void reset_sendsWithAcademy() {
        for (Role role : List.of(Role.STUDENT, Role.ACADEMY_ADMIN)) {
            reset(events);
            when(users.findByUsername("hong123")).thenReturn(Optional.of(user(role, 7L, EMAIL)));

            service.send(open(PASSWORD_RESET, "hong123"));

            assertThat(published().academyId()).isEqualTo(7L);
        }
    }

    @Test
    @DisplayName("재설정 대상이 아니면 일치할 수 없는 값을 저장하고 메일을 보내지 않는다")
    void reset_noMail_storesDash() {
        for (Optional<User> found : List.of(Optional.<User>empty(),
                Optional.of(user(Role.STUDENT, 7L, "other@example.com")),
                Optional.of(user(Role.SUPER_ADMIN, null, EMAIL)))) {
            reset(codes);
            when(codes.issue(any(), anyString(), anyString())).thenReturn(IssueResult.ISSUED);
            when(users.findByUsername("hong123")).thenReturn(found);

            service.send(open(PASSWORD_RESET, "hong123"));

            verify(codes).issue(PASSWORD_RESET, EMAIL, "-");
        }
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("승인 대기·정지 계정에도 보낸다")
    void reset_and_find_sendRegardlessOfStatus() {
        for (UserStatus status : List.of(UserStatus.PENDING, UserStatus.SUSPENDED)) {
            reset(events);
            User user = user(Role.STUDENT, 7L, EMAIL, status);
            when(users.findByUsername("hong123")).thenReturn(Optional.of(user));
            when(users.findAllByEmail(EMAIL)).thenReturn(List.of(user));

            service.send(open(PASSWORD_RESET, "hong123"));
            assertThat(published().purpose()).isEqualTo(PASSWORD_RESET);
            reset(events);
            service.send(open(FIND_LOGIN_ID, null));
            assertThat(published().purpose()).isEqualTo(FIND_LOGIN_ID);
        }
    }

    @Test
    void reset_blankUsername_400() {
        for (String username : new String[]{null, "  "}) {
            assertInvalidInput(() -> service.send(open(PASSWORD_RESET, username)), "username");
        }
        verifyNoInteractions(codes, events);
    }

    @Test
    void signup_400() {
        assertInvalidInput(() -> service.send(open(SIGNUP, null)), "purpose");
        verifyNoInteractions(codes, events);
    }

    @Test
    @DisplayName("이메일 변경은 학생 본인만, 탈퇴·정지면 거절한다")
    void change_rejected() {
        assertCode(() -> service.send(open(CHANGE_EMAIL, null)), "UNAUTHORIZED");
        assertCode(() -> service.send(change(Role.ACADEMY_ADMIN)), "FORBIDDEN");
        assertCode(() -> service.send(change(Role.SUPER_ADMIN)), "FORBIDDEN");
        when(accountStatuses.findStatus(72L, 7L)).thenReturn(Optional.empty());
        assertCode(() -> service.send(change(Role.STUDENT)), "UNAUTHORIZED");
        when(accountStatuses.findStatus(72L, 7L)).thenReturn(Optional.of(new AccountStatus(true, false)));
        assertCode(() -> service.send(change(Role.STUDENT)), "ACCOUNT_SUSPENDED");
        when(accountStatuses.findStatus(72L, 7L)).thenReturn(Optional.of(new AccountStatus(false, true)));
        assertCode(() -> service.send(change(Role.STUDENT)), "ACADEMY_SUSPENDED");

        verifyNoInteractions(users, codes, events);
    }

    @Test
    void change_duplicated_409() {
        when(users.existsByEmail(7L, EMAIL)).thenReturn(true);

        assertCode(() -> service.send(change(Role.STUDENT)), "EMAIL_DUPLICATED");

        verifyNoInteractions(codes, events);
    }

    @Test
    void change_sends() {
        service.send(change(Role.STUDENT));

        assertThat(published().email()).isEqualTo(EMAIL);
        assertThat(published().academyId()).isEqualTo(7L);
    }

    @Test
    @DisplayName("간격·하루 횟수 제한이면 429이고 메일이 없다")
    void send_limits() {
        when(users.findByUsername("hong123")).thenReturn(Optional.of(user(Role.STUDENT, 7L, EMAIL)));
        when(codes.issue(any(), anyString(), anyString())).thenReturn(IssueResult.TOO_SOON);
        assertCode(() -> service.send(open(PASSWORD_RESET, "hong123")), "TOO_MANY_REQUESTS");
        when(codes.issue(any(), anyString(), anyString())).thenReturn(IssueResult.DAILY_EXCEEDED);
        assertCode(() -> service.send(open(PASSWORD_RESET, "hong123")), "DAILY_LIMIT_EXCEEDED");

        verify(events, never()).publishEvent(any(Object.class));
    }

    @Test
    void verify_results() {
        when(codes.verify(eq(SIGNUP), eq(EMAIL), anyString())).thenReturn(VerifyResult.matched(212));
        assertThat(service.verify(SIGNUP, EMAIL, "482913")).isEqualTo(212);

        when(codes.verify(eq(PASSWORD_RESET), eq(EMAIL), anyString())).thenReturn(VerifyResult.mismatched());
        assertCode(() -> service.verify(PASSWORD_RESET, EMAIL, "482913"), "INVALID_EMAIL_CODE");
        when(codes.verify(eq(PASSWORD_RESET), eq(EMAIL), anyString())).thenReturn(VerifyResult.tooManyAttempts());
        assertCode(() -> service.verify(PASSWORD_RESET, EMAIL, "482913"), "TOO_MANY_ATTEMPTS");
    }

    @Test
    void verify_purposeNotAllowed_400() {
        for (EmailCodePurpose purpose : List.of(FIND_LOGIN_ID, CHANGE_EMAIL)) {
            assertInvalidInput(() -> service.verify(purpose, EMAIL, "482913"), "purpose");
        }
        verifyNoInteractions(codes);
    }

    @Test
    void hidesEmailAndCode(CapturedOutput output) {
        SendEmailCodeCommand command = change(Role.STUDENT);
        service.send(command);
        EmailCodeIssuedEvent event = published();
        when(codes.verify(SIGNUP, EMAIL, "482913")).thenReturn(VerifyResult.matched(1));
        service.verify(SIGNUP, EMAIL, "482913");

        assertThat(output.toString() + command + event)
                .contains("event=email_code_requested")
                .doesNotContain(EMAIL, event.code(), "482913");
    }

    private static SendEmailCodeCommand open(EmailCodePurpose purpose, String username) {
        return new SendEmailCodeCommand(purpose, EMAIL, username, null, null, null);
    }

    private static SendEmailCodeCommand change(Role role) {
        return new SendEmailCodeCommand(CHANGE_EMAIL, EMAIL, null, 72L, role, 7L);
    }

    private static User user(Role role, Long academyId, String email) {
        return user(role, academyId, email, UserStatus.ACTIVE);
    }

    private static User user(Role role, Long academyId, String email, UserStatus status) {
        return User.reconstruct(1L, academyId, role, status, null, "hong123", "hash", "홍길동", email);
    }

    private EmailCodeIssuedEvent published() {
        ArgumentCaptor<EmailCodeIssuedEvent> captor = ArgumentCaptor.forClass(EmailCodeIssuedEvent.class);
        verify(events).publishEvent(captor.capture());
        return captor.getValue();
    }

    private static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(DomainException.class,
                e -> assertThat(e.getErrorCode().getCode()).isEqualTo(code));
    }

    private static void assertInvalidInput(Runnable action, String field) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(DomainException.class, e -> {
            assertThat(e.getErrorCode().getCode()).isEqualTo("INVALID_INPUT");
            assertThat((List<?>) e.getDetails().get("errors"))
                    .singleElement()
                    .isInstanceOfSatisfying(InvalidField.class, error -> assertThat(error.field()).isEqualTo(field));
        });
    }
}
