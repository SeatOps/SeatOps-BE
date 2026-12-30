package deachanPJ.deachan.domain.user.application.service;

import deachanPJ.deachan.domain.user.application.usecase.AcceptInvitationCommand;
import deachanPJ.deachan.domain.user.application.usecase.AdminInvitedEvent;
import deachanPJ.deachan.domain.user.application.usecase.InviteAdminCommand;
import deachanPJ.deachan.domain.user.application.usecase.InviteAdminResult;
import deachanPJ.deachan.domain.user.domain.exception.UserErrorCode;
import deachanPJ.deachan.domain.user.domain.model.AdminInvitation;
import deachanPJ.deachan.domain.user.domain.model.InvitationToken;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.model.UserStatus;
import deachanPJ.deachan.domain.user.domain.repository.AcademyReader;
import deachanPJ.deachan.domain.user.domain.repository.AdminInvitationRepository;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.global.error.DomainException;
import deachanPJ.deachan.global.error.ErrorCode;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.global.security.Role;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminInvitationServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);
    private static final InviteAdminCommand INVITE =
            new InviteAdminCommand(7L, "김원장", "ytadmin", "admin@example.com");

    @Mock
    AdminInvitationRepository invitations;
    @Mock
    UserRepository users;
    @Mock
    AcademyReader academyReader;
    @Mock
    PasswordEncoder passwordEncoder;
    @Mock
    ApplicationEventPublisher eventPublisher;

    AdminInvitationService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.from(NOW.atZone(ZONE)), ZONE);
        service = new AdminInvitationService(
                invitations, users, academyReader, passwordEncoder, eventPublisher, clock);
    }

    @Test
    void invite_throws_whenAcademyMissing() {
        given(academyReader.getName(7L)).willThrow(new NotFoundException(AcademyErrorCode.ACADEMY_NOT_FOUND));

        assertCode(() -> service.invite(INVITE), AcademyErrorCode.ACADEMY_NOT_FOUND);
        verify(invitations, never()).save(any());
    }

    @Test
    void invite_throws_whenUsernameTaken() {
        given(users.existsByUsername("ytadmin")).willReturn(true);

        assertCode(() -> service.invite(INVITE), UserErrorCode.LOGIN_ID_DUPLICATED);
        verify(invitations, never()).save(any());
    }

    @Test
    void invite_throws_whenEmailTaken() {
        given(users.existsByEmail(7L, "admin@example.com")).willReturn(true);

        assertCode(() -> service.invite(INVITE), UserErrorCode.EMAIL_DUPLICATED);
        verify(invitations, never()).save(any());
    }

    @Test
    void invite_throws_whenOtherAcademysInvitationHoldsUsername() {
        given(invitations.findValidByUsername("ytadmin", NOW)).willReturn(List.of(
                invitation(1L, 7L, "admin@example.com"), invitation(2L, 8L, "admin@example.com")));

        assertCode(() -> service.invite(INVITE), UserErrorCode.LOGIN_ID_DUPLICATED);
        verify(invitations, never()).expire(any(), any(), any(), any());
    }

    @Test
    void invite_savesHashNotToken_andExpiresIn24h() {
        givenSaveAssignsId();

        InviteAdminResult result = service.invite(INVITE);

        ArgumentCaptor<AdminInvitation> saved = ArgumentCaptor.forClass(AdminInvitation.class);
        ArgumentCaptor<AdminInvitedEvent> event = ArgumentCaptor.forClass(AdminInvitedEvent.class);
        verify(invitations).save(saved.capture());
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(saved.getValue().getTokenHash()).isEqualTo(InvitationToken.hash(event.getValue().token()));
        assertThat(result).isEqualTo(new InviteAdminResult(99L, NOW.plusHours(24), false));
    }

    @Test
    void invite_resends_andExpiresAllPrevious_whenSameAcademy() {
        // 1번은 이메일을 잘못 적은 초대
        given(invitations.findValidByUsername("ytadmin", NOW)).willReturn(List.of(
                invitation(1L, 7L, "typo@example.com"), invitation(2L, 7L, "admin@example.com")));
        given(invitations.expire(any(), any(), any(), any())).willReturn(true);
        givenSaveAssignsId();

        assertThat(service.invite(INVITE).resent()).isTrue();
        verify(invitations).expire(7L, 1L, NOW.plusHours(1), NOW);
        verify(invitations).expire(7L, 2L, NOW.plusHours(1), NOW);
    }

    @Test
    void invite_resendsToNewEmail_whenOnlyEmailDiffers() {
        given(invitations.findValidByUsername("ytadmin", NOW))
                .willReturn(List.of(invitation(1L, 7L, "typo@example.com")));
        given(invitations.expire(any(), any(), any(), any())).willReturn(true);
        givenSaveAssignsId();

        assertThat(service.invite(INVITE).resent()).isTrue();

        ArgumentCaptor<AdminInvitation> saved = ArgumentCaptor.forClass(AdminInvitation.class);
        ArgumentCaptor<AdminInvitedEvent> event = ArgumentCaptor.forClass(AdminInvitedEvent.class);
        verify(invitations).expire(7L, 1L, NOW.plusHours(1), NOW);
        verify(invitations).save(saved.capture());
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("admin@example.com");
        assertThat(event.getValue().email()).isEqualTo("admin@example.com");
    }

    @Test
    void invite_throws_whenPreviousAcceptedOrReplacedMeanwhile() {
        given(invitations.findValidByUsername("ytadmin", NOW))
                .willReturn(List.of(invitation(1L, 7L, "typo@example.com")));
        given(invitations.expire(7L, 1L, NOW.plusHours(1), NOW)).willReturn(false);

        assertCode(() -> service.invite(INVITE), UserErrorCode.LOGIN_ID_DUPLICATED);
        verify(invitations, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void accept_createsActiveAcademyAdmin() {
        givenValidToken();
        given(invitations.markUsed(7L, 1L, NOW.plusHours(1), NOW)).willReturn(true);
        given(passwordEncoder.encode("abcd1234")).willReturn("encoded");
        ArgumentCaptor<User> user = ArgumentCaptor.forClass(User.class);
        given(users.save(user.capture())).willAnswer(call -> call.getArgument(0));

        assertThat(service.accept(accept(null))).isEqualTo("ytadmin");
        assertThat(user.getValue().getAcademyId()).isEqualTo(7L);
        assertThat(user.getValue().getRole()).isEqualTo(Role.ACADEMY_ADMIN);
        assertThat(user.getValue().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getValue().getPassword()).isEqualTo("encoded");
    }

    @Test
    void accept_throws_whenTokenInvalid() {
        assertCode(() -> service.accept(accept(null)), UserErrorCode.INVALID_INVITATION);
        verify(users, never()).save(any());
    }

    @Test
    void accept_throws_whenAlreadyUsedConcurrently() {
        givenValidToken();
        given(invitations.markUsed(7L, 1L, NOW.plusHours(1), NOW)).willReturn(false);

        assertCode(() -> service.accept(accept(null)), UserErrorCode.INVALID_INVITATION);
        verify(users, never()).save(any());
    }

    @Test
    void accept_usesRequestedUsername() {
        givenValidToken();
        given(invitations.markUsed(7L, 1L, NOW.plusHours(1), NOW)).willReturn(true);
        given(users.save(any())).willAnswer(call -> call.getArgument(0));

        assertThat(service.accept(accept("newadmin"))).isEqualTo("newadmin");
    }

    @Test
    void accept_throws_whenRequestedUsernameHeldByOthers() {
        givenValidToken();
        given(invitations.findValidByUsername("newadmin", NOW))
                .willReturn(List.of(invitation(2L, 8L, "other@example.com")));

        assertCode(() -> service.accept(accept("newadmin")), UserErrorCode.LOGIN_ID_DUPLICATED);
        verify(invitations, never()).markUsed(any(), any(), any(), any());
    }

    @Test
    void accept_mapsUniqueViolations() {
        givenValidToken();
        given(invitations.markUsed(7L, 1L, NOW.plusHours(1), NOW)).willReturn(true);
        given(users.save(any()))
                .willThrow(new DataIntegrityViolationException("Duplicate entry for key 'users.uk_users_academy_email'"))
                .willThrow(new DataIntegrityViolationException("Duplicate entry for key 'users.uk_users_username'"));

        assertCode(() -> service.accept(accept(null)), UserErrorCode.EMAIL_DUPLICATED);
        assertCode(() -> service.accept(accept(null)), UserErrorCode.LOGIN_ID_DUPLICATED);
    }

    private void givenSaveAssignsId() {
        given(invitations.save(any())).willAnswer(call -> {
            AdminInvitation i = call.getArgument(0);
            return AdminInvitation.reconstruct(99L, i.getAcademyId(), i.getName(), i.getUsername(),
                    i.getEmail(), i.getTokenHash(), i.getExpiresAt(), null);
        });
    }

    private void givenValidToken() {
        given(invitations.findValidByTokenHash(InvitationToken.hash("token"), NOW))
                .willReturn(Optional.of(invitation(1L, 7L, "admin@example.com")));
    }

    private static AcceptInvitationCommand accept(String username) {
        return new AcceptInvitationCommand("token", "abcd1234", username);
    }

    private static AdminInvitation invitation(Long id, Long academyId, String email) {
        return AdminInvitation.reconstruct(
                id, academyId, "김원장", "ytadmin", email, new byte[32], NOW.plusHours(1), null);
    }

    private static void assertCode(ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(DomainException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(code));
    }
}
