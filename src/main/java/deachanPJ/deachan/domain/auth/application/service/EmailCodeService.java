package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.auth.application.usecase.EmailCodeIssuedEvent;
import deachanPJ.deachan.domain.auth.application.usecase.EmailCodeUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.SendEmailCodeCommand;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.exception.EmailCodeLimitException;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.domain.auth.domain.model.IssueResult;
import deachanPJ.deachan.domain.auth.domain.model.VerifyResult;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodePort;
import deachanPJ.deachan.domain.user.domain.exception.UserErrorCode;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.ForbiddenException;
import deachanPJ.deachan.global.error.InvalidField;
import deachanPJ.deachan.global.error.UnauthorizedException;
import deachanPJ.deachan.global.error.ValidationException;
import deachanPJ.deachan.global.security.AccountStatusRepository;
import deachanPJ.deachan.global.security.AccountStatusRepository.AccountStatus;
import deachanPJ.deachan.global.security.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Redis를 기다리는 동안 DB 커넥션을 붙잡지 않게 @Transactional 미사용 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailCodeService implements EmailCodeUseCase {

    /** 메일을 보내지 않는 요청의 저장값. 6자리 숫자와 일치 불가 */
    private static final String NO_CODE = "-";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailCodePort emailCodePort;
    private final UserRepository userRepository;
    private final AccountStatusRepository accountStatusRepository;
    private final ApplicationEventPublisher eventPublisher;

    /** 메일 받을 곳. academyId는 메일의 학원 이름용 */
    private record Target(String email, Long academyId) {
    }

    /** 대상 확인 → 번호 발급 → 대상이 있을 때만 메일 이벤트 */
    @Override
    public void send(SendEmailCodeCommand command) {
        Target target = switch (command.purpose()) {
            case FIND_LOGIN_ID -> findLoginIdTarget(command);
            case PASSWORD_RESET -> passwordResetTarget(command);
            case CHANGE_EMAIL -> changeEmailTarget(command);
            // 수업 코드 조회 API가 생기면 지원
            case SIGNUP -> throw invalid("purpose", "회원가입 인증번호는 아직 지원하지 않습니다");
        };
        String email = target == null ? command.email() : target.email();
        String code = target == null ? NO_CODE : String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));

        IssueResult result = emailCodePort.issue(command.purpose(), email, code);
        if (result == IssueResult.TOO_SOON) {
            throw new EmailCodeLimitException(AuthErrorCode.TOO_MANY_REQUESTS);
        }
        if (result == IssueResult.DAILY_EXCEEDED) {
            throw new EmailCodeLimitException(AuthErrorCode.DAILY_LIMIT_EXCEEDED);
        }
        if (target != null) {
            eventPublisher.publishEvent(
                    new EmailCodeIssuedEvent(command.purpose(), email, code, target.academyId()));
        }
        log.info("event=email_code_requested purpose={}", command.purpose());
    }

    @Override
    public int verify(EmailCodePurpose purpose, String email, String code) {
        if (purpose != EmailCodePurpose.SIGNUP && purpose != EmailCodePurpose.PASSWORD_RESET) {
            throw invalid("purpose", "회원가입, 비밀번호 재설정만 확인할 수 있습니다");
        }
        VerifyResult result = emailCodePort.verify(purpose, email, code);
        return switch (result.status()) {
            case MATCHED -> result.expiresInSeconds();
            case MISMATCHED -> throw new ValidationException(AuthErrorCode.INVALID_EMAIL_CODE);
            case TOO_MANY_ATTEMPTS -> throw new EmailCodeLimitException(AuthErrorCode.TOO_MANY_ATTEMPTS);
        };
    }

    private Target findLoginIdTarget(SendEmailCodeCommand command) {
        return userRepository.findAllByEmail(command.email()).stream()
                .filter(user -> isMember(user, command.email()))
                .findFirst()
                .map(user -> new Target(user.getEmail(), null))
                .orElse(null);
    }

    private Target passwordResetTarget(SendEmailCodeCommand command) {
        if (command.username() == null || command.username().isBlank()) {
            throw invalid("username", "아이디를 입력해 주세요");
        }
        return userRepository.findByUsername(command.username())
                .filter(user -> isMember(user, command.email()))
                .map(user -> new Target(user.getEmail(), user.getAcademyId()))
                .orElse(null);
    }

    /** 공개 API라 상태 재확인 인터셉터가 건너뛰므로 여기서 확인 */
    private Target changeEmailTarget(SendEmailCodeCommand command) {
        if (command.userId() == null) {
            throw new UnauthorizedException(CommonErrorCode.UNAUTHORIZED);
        }
        if (command.role() != Role.STUDENT) {
            throw new ForbiddenException(CommonErrorCode.FORBIDDEN);
        }
        AccountStatus status = accountStatusRepository.findStatus(command.userId(), command.academyId())
                .orElseThrow(() -> new UnauthorizedException(CommonErrorCode.UNAUTHORIZED));
        if (status.userSuspended()) {
            throw new ForbiddenException(CommonErrorCode.ACCOUNT_SUSPENDED);
        }
        if (status.academySuspended()) {
            throw new ForbiddenException(CommonErrorCode.ACADEMY_SUSPENDED);
        }
        if (userRepository.existsByEmail(command.academyId(), command.email())) {
            throw new ConflictException(UserErrorCode.EMAIL_DUPLICATED);
        }
        return new Target(command.email(), command.academyId());
    }

    /** 학생·원장이고 이메일이 대소문자만 다른 경우까지 일치. DB는 악센트도 같게 보므로 한 번 더 비교 */
    private boolean isMember(User user, String email) {
        return (user.getRole() == Role.STUDENT || user.getRole() == Role.ACADEMY_ADMIN)
                && user.getEmail().toLowerCase(Locale.ROOT).equals(email.toLowerCase(Locale.ROOT));
    }

    private ValidationException invalid(String field, String reason) {
        return new ValidationException(CommonErrorCode.INVALID_INPUT, CommonErrorCode.INVALID_INPUT.getMessage(),
                Map.of("errors", List.of(new InvalidField(field, reason))));
    }
}
