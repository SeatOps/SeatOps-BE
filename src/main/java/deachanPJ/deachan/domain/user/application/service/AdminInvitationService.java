package deachanPJ.deachan.domain.user.application.service;

import deachanPJ.deachan.domain.user.application.usecase.AcceptInvitationCommand;
import deachanPJ.deachan.domain.user.application.usecase.AdminInvitationUseCase;
import deachanPJ.deachan.domain.user.application.usecase.AdminInvitedEvent;
import deachanPJ.deachan.domain.user.application.usecase.InviteAdminCommand;
import deachanPJ.deachan.domain.user.application.usecase.InviteAdminResult;
import deachanPJ.deachan.domain.user.domain.exception.UserErrorCode;
import deachanPJ.deachan.domain.user.domain.model.AdminInvitation;
import deachanPJ.deachan.domain.user.domain.model.InvitationToken;
import deachanPJ.deachan.domain.user.domain.model.User;
import deachanPJ.deachan.domain.user.domain.repository.AcademyReader;
import deachanPJ.deachan.domain.user.domain.repository.AdminInvitationRepository;
import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.ValidationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 관리자 초대 발송·수락 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminInvitationService implements AdminInvitationUseCase {

    private final AdminInvitationRepository adminInvitationRepository;
    private final UserRepository userRepository;
    private final AcademyReader academyReader;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** 초대 저장 후 메일 이벤트 발행. 같은 학원·아이디 재초대는 재발송 처리 */
    @Override
    @Transactional
    public InviteAdminResult invite(InviteAdminCommand command) {
        Long academyId = command.academyId();
        // 학원 존재 확인 겸 메일 제목용 이름 조회
        String academyName = academyReader.getName(academyId);
        LocalDateTime now = LocalDateTime.now(clock);

        if (userRepository.existsByUsername(command.username())) {
            throw new ConflictException(UserErrorCode.LOGIN_ID_DUPLICATED);
        }
        if (userRepository.existsByEmail(academyId, command.email())) {
            throw new ConflictException(UserErrorCode.EMAIL_DUPLICATED);
        }
        // 이 아이디의 유효 초대가 모두 같은 학원 것일 때만 재발송 허용 (빈 목록이면 첫 초대)
        // 이메일 오타를 바로 고쳐 보낼 수 있도록 이메일은 비교 제외
        List<AdminInvitation> previous = adminInvitationRepository.findValidByUsername(command.username(), now);
        if (!previous.stream().allMatch(invitation -> invitation.getAcademyId().equals(academyId))) {
            throw new ConflictException(UserErrorCode.LOGIN_ID_DUPLICATED);
        }
        // 옛 링크 무효화 (삭제 대신 만료 처리로 기록 보존)
        // 그사이 수락됐거나 다른 재초대가 먼저 처리됐으면 거절 (관리자 권한 이중 발급 방지)
        for (AdminInvitation invitation : previous) {
            if (!adminInvitationRepository.expire(
                    academyId, invitation.getId(), invitation.getExpiresAt(), now)) {
                throw new ConflictException(UserErrorCode.LOGIN_ID_DUPLICATED,
                        "초대 상태가 방금 바뀌었습니다. 확인 후 다시 시도해 주세요", Map.of());
            }
        }

        // 원문 토큰은 메일에만 사용, DB에는 해시만 저장
        String token = InvitationToken.generate();
        AdminInvitation saved = adminInvitationRepository.save(AdminInvitation.issue(
                academyId, command.name(), command.username(), command.email(), InvitationToken.hash(token), now));

        // 메일은 커밋 후 비동기 발송 (SMTP 대기 동안 DB 커넥션 점유 방지)
        eventPublisher.publishEvent(new AdminInvitedEvent(
                saved.getId(), academyName, saved.getName(), saved.getUsername(), saved.getEmail(), token));

        boolean resent = !previous.isEmpty();
        log.info("event=admin_invitation_created invitationId={} targetAcademyId={} resent={}",
                saved.getId(), academyId, resent);
        return new InviteAdminResult(saved.getId(), saved.getExpiresAt(), resent);
    }

    /** 초대 토큰 확인 후 학원 관리자 계정 생성 */
    @Override
    @Transactional
    public String accept(AcceptInvitationCommand command) {
        LocalDateTime now = LocalDateTime.now(clock);
        // 없음·만료·사용됨을 구분하지 않는 단일 오류
        AdminInvitation invitation = adminInvitationRepository
                .findValidByTokenHash(InvitationToken.hash(command.token()), now)
                .orElseThrow(() -> new ValidationException(UserErrorCode.INVALID_INVITATION));

        // 아이디를 새로 고른 경우에는 다른 사람의 유효 초대와도 중복 확인
        String username = command.username() != null ? command.username() : invitation.getUsername();
        if (userRepository.existsByUsername(username)
                || (command.username() != null && isHeldByOthers(username, invitation, now))) {
            throw usernameTaken();
        }
        if (userRepository.existsByEmail(invitation.getAcademyId(), invitation.getEmail())) {
            throw new ConflictException(UserErrorCode.EMAIL_DUPLICATED);
        }
        // 조건부 UPDATE로 동시 수락 중 한 건만 통과. 그사이 재발송으로 만료된 초대도 거절
        if (!adminInvitationRepository.markUsed(
                invitation.getAcademyId(), invitation.getId(), invitation.getExpiresAt(), now)) {
            throw new ValidationException(UserErrorCode.INVALID_INVITATION);
        }
        try {
            User created = userRepository.save(User.createAcademyAdmin(
                    invitation.getAcademyId(), username, passwordEncoder.encode(command.password()),
                    invitation.getName(), invitation.getEmail()));
            log.info("event=admin_invitation_accepted invitationId={} createdUserId={}",
                    invitation.getId(), created.getId());
        } catch (DataIntegrityViolationException e) {
            // 중복 확인과 저장 사이에 끼어든 가입을 UNIQUE 제약으로 차단. 롤백되어 초대는 재사용 가능
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains("uk_users_academy_email")) {
                throw new ConflictException(UserErrorCode.EMAIL_DUPLICATED);
            }
            throw usernameTaken();
        }
        return username;
    }

    private boolean isHeldByOthers(String username, AdminInvitation mine, LocalDateTime now) {
        return adminInvitationRepository.findValidByUsername(username, now).stream()
                .anyMatch(other -> !other.isSamePerson(mine.getAcademyId(), mine.getEmail()));
    }

    private ConflictException usernameTaken() {
        return new ConflictException(UserErrorCode.LOGIN_ID_DUPLICATED,
                "이미 사용 중인 아이디입니다. 다른 아이디를 입력해 주세요", Map.of());
    }
}
