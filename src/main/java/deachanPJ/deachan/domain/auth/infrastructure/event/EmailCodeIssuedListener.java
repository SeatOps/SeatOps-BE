package deachanPJ.deachan.domain.auth.infrastructure.event;

import deachanPJ.deachan.domain.auth.application.usecase.EmailCodeIssuedEvent;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodeMail;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodeMailPort;
import deachanPJ.deachan.domain.user.domain.repository.AcademyReader;
import deachanPJ.deachan.global.config.AsyncConfig;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** 번호 발급 후 메일 발송. 트랜잭션이 없어 @EventListener. 자동 재시도 없음 (다시 요청이 재시도) */
@Slf4j
@Component
public class EmailCodeIssuedListener {

    private final EmailCodeMailPort emailCodeMailPort;
    private final AcademyReader academyReader;
    /** Prometheus 이름: email_code_mail_failed_total */
    private final Counter mailFailed;

    public EmailCodeIssuedListener(
            EmailCodeMailPort emailCodeMailPort, AcademyReader academyReader, MeterRegistry registry) {
        this.emailCodeMailPort = emailCodeMailPort;
        this.academyReader = academyReader;
        this.mailFailed = registry.counter("email.code.mail.failed");
    }

    @Async(AsyncConfig.MAIL_EXECUTOR)
    @EventListener
    public void onIssued(EmailCodeIssuedEvent event) {
        try {
            // 요청 스레드에서 조회하면 회원일 때만 응답이 느려짐
            String academyName = event.academyId() == null ? null : academyReader.getName(event.academyId());
            emailCodeMailPort.send(new EmailCodeMail(event.email(), academyName, event.purpose(), event.code()));
            log.info("event=email_code_mail_sent purpose={}", event.purpose());
        } catch (RuntimeException e) {
            mailFailed.increment();
            // 예외 메시지에 이메일이 섞일 수 있어 종류만 기록
            log.warn("event=email_code_mail_failed purpose={} reason={}",
                    event.purpose(), e.getClass().getSimpleName());
        }
    }
}
