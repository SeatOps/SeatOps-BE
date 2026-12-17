package deachanPJ.deachan.domain.user.application.service;

import deachanPJ.deachan.domain.user.application.usecase.CreateFirstSuperAdminCommand;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.model.UserStatus;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.security.Role;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class SuperAdminBootstrapServiceTest {

    private static final CreateFirstSuperAdminCommand COMMAND =
            new CreateFirstSuperAdminCommand("root", "first-pass-1", "운영자", "root@example.com");

    @Mock
    UserRepository userRepository;

    final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Test
    @DisplayName("슈퍼어드민이 없으면 비밀번호를 해시로 바꿔 학원 없는 ACTIVE 계정을 만든다")
    void creates(CapturedOutput output) {
        given(userRepository.save(any())).willAnswer(call -> call.getArgument(0));

        service().createFirstSuperAdmin(COMMAND);

        ArgumentCaptor<User> saved = ArgumentCaptor.captor();
        verify(userRepository).save(saved.capture());
        User user = saved.getValue();
        assertThat(user.getRole()).isEqualTo(Role.SUPER_ADMIN);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.getAcademyId()).isNull();
        assertThat(user.getLoginId()).isEqualTo("root");
        assertThat(passwordEncoder.matches("first-pass-1", user.getPasswordHash())).isTrue();
        assertThat(output).contains("event=super_admin_bootstrap_created")
                .doesNotContain("first-pass-1", "root@example.com", user.getPasswordHash());
    }

    @Test
    @DisplayName("이미 슈퍼어드민이 있으면 건너뛴다")
    void skipsWhenExists() {
        given(userRepository.existsSuperAdmin()).willReturn(true);

        service().createFirstSuperAdmin(COMMAND);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("값이 하나도 없으면 조용히, 일부만 있으면 경고를 남기고 건너뛴다")
    void skipsWithoutSettings(CapturedOutput output) {
        service().createFirstSuperAdmin(new CreateFirstSuperAdminCommand("", "", "", ""));
        verifyNoInteractions(userRepository);
        assertThat(output).doesNotContain("super_admin_bootstrap");

        service().createFirstSuperAdmin(new CreateFirstSuperAdminCommand("root", "", "운영자", "root@example.com"));
        verify(userRepository, never()).save(any());
        assertThat(output).contains("event=super_admin_bootstrap_skipped reason=INCOMPLETE_SETTINGS");
    }

    @Test
    @DisplayName("서버 두 대가 동시에 떠서 아이디가 겹쳐도 서버는 뜬다")
    void duplicateDoesNotStopStartup() {
        given(userRepository.save(any())).willThrow(new DataIntegrityViolationException("duplicate"));

        assertThatCode(() -> service().createFirstSuperAdmin(COMMAND)).doesNotThrowAnyException();
    }

    private SuperAdminBootstrapService service() {
        return new SuperAdminBootstrapService(userRepository, passwordEncoder);
    }
}
