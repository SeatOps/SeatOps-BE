package deachanPJ.deachan.domain.user.infrastructure.event;

import deachanPJ.deachan.domain.user.application.usecase.AdminInvitedEvent;
import deachanPJ.deachan.domain.user.domain.model.InvitationMail;
import deachanPJ.deachan.domain.user.domain.repository.InvitationMailPort;
import deachanPJ.deachan.global.config.AsyncConfig;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 초대 저장 커밋 후 메일 발송. 자동 재시도 없음 (재초대가 재시도) */
@Slf4j
@Component
public class AdminInvitedListener {

    private final InvitationMailPort invitationMailPort;
    /** Prometheus 이름: admin_invitation_mail_failed_total */
    private final Counter mailFailed;

    public AdminInvitedListener(InvitationMailPort invitationMailPort, MeterRegistry registry) {
        this.invitationMailPort = invitationMailPort;
        this.mailFailed = registry.counter("admin.invitation.mail.failed");
    }

    @Async(AsyncConfig.EVENT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInvited(AdminInvitedEvent event) {
        try {
            invitationMailPort.send(new InvitationMail(
                    event.email(), event.academyName(), event.name(), event.username(), event.token()));
            log.info("event=admin_invitation_mail_sent invitationId={}", event.invitationId());
        // 템플릿 오류처럼 MailException이 아닌 실패도 지표에 포함
        } catch (RuntimeException e) {
            mailFailed.increment();
            // 예외 메시지에 이메일이 섞일 수 있어 종류만 기록
            log.warn("event=admin_invitation_mail_failed invitationId={} reason={}",
                    event.invitationId(), e.getClass().getSimpleName());
        }
    }
}
