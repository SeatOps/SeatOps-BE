package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.auth.application.usecase.AccountRecoveryUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.FoundAccount;
import deachanPJ.deachan.domain.auth.application.usecase.ResetPasswordCommand;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodePort;
import deachanPJ.deachan.domain.auth.domain.repository.LoginAttemptPort;
import deachanPJ.deachan.domain.auth.domain.repository.RefreshSessionPort;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.repository.AcademyReader;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.error.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 대상이 있으면 번호를 소모하고, 없으면 확인만 해 번호를 남긴 채 404.
 * Redis·BCrypt를 기다리는 동안 DB 커넥션을 붙잡지 않게 @Transactional 미사용
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AccountRecoveryService implements AccountRecoveryUseCase {

    private final EmailCodePort emailCodePort;
    private final UserRepository userRepository;
    private final AcademyReader academyReader;
    private final RefreshSessionPort refreshSessionPort;
    private final LoginAttemptPort loginAttemptPort;
    private final PasswordEncoder passwordEncoder;

    @Override
    public List<FoundAccount> findLoginIds(String email, String code) {
        List<User> members = userRepository.findAllByEmail(email).stream()
                .filter(user -> user.isRecoverableBy(email))
                .sorted(Comparator.comparing(User::getId))
                .toList();
        checkCode(EmailCodePurpose.FIND_LOGIN_ID, email, code, !members.isEmpty());

        return members.stream()
                .map(user -> new FoundAccount(user.getUsername(), academyReader.getName(user.getAcademyId())))
                .toList();
    }

    /** 번호 소모 → 세션 삭제 → 잠금 해제 → 비밀번호 변경. 중간에 실패해도 옛 세션이 남은 채 바뀌지 않는 순서 */
    @Override
    public void resetPassword(ResetPasswordCommand command) {
        User user = userRepository.findByUsername(command.username())
                .filter(found -> found.isRecoverableBy(command.email()))
                .orElse(null);
        checkCode(EmailCodePurpose.PASSWORD_RESET, command.email(), command.code(), user != null);

        String passwordHash = passwordEncoder.encode(command.newPassword());
        refreshSessionPort.revokeAll(List.of(user.getId()));
        // 로그인 실패 횟수는 저장된 아이디의 소문자로 센다
        loginAttemptPort.unlock(user.getUsername().toLowerCase(Locale.ROOT));
        if (!userRepository.updatePassword(user.getAcademyId(), user.getId(), passwordHash)) {
            throw memberNotFound();
        }
        log.info("event=auth_password_reset loginUserId={}", user.getId());
    }

    /** 번호 오류가 회원 없음보다 먼저 */
    private void checkCode(EmailCodePurpose purpose, String email, String code, boolean memberExists) {
        EmailCodeService.requireMatched(memberExists
                ? emailCodePort.consume(purpose, email, code)
                : emailCodePort.verify(purpose, email, code));
        if (!memberExists) {
            throw memberNotFound();
        }
    }

    private NotFoundException memberNotFound() {
        return new NotFoundException(AuthErrorCode.MEMBER_NOT_FOUND);
    }
}
