package deachanPJ.deachan.domain.auth.infrastructure.event;

import deachanPJ.deachan.domain.auth.application.usecase.EmailCodeIssuedEvent;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodeMail;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.domain.auth.domain.repository.EmailCodeMailPort;
import deachanPJ.deachan.domain.user.domain.repository.AcademyReader;
import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.NotFoundException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mail.MailSendException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(OutputCaptureExtension.class)
class EmailCodeIssuedListenerTest {

    private final EmailCodeMailPort mails = mock(EmailCodeMailPort.class);
    private final AcademyReader academies = mock(AcademyReader.class);
    private final MeterRegistry registry = new SimpleMeterRegistry();
    private final EmailCodeIssuedListener listener = new EmailCodeIssuedListener(mails, academies, registry);

    @Test
    void sends_withAcademyName() {
        given(academies.getName(7L)).willReturn("대찬학원");

        listener.onIssued(event(7L));

        assertThat(sent().academyName()).isEqualTo("대찬학원");
    }

    @Test
    void find_skipsAcademyLookup() {
        listener.onIssued(event(null));

        assertThat(sent().academyName()).isNull();
        verifyNoInteractions(academies);
    }

    @Test
    @DisplayName("발송·템플릿·조회 실패를 삼키고 지표와 예외 종류만 남긴다")
    void failure_countsAndHidesValues(CapturedOutput output) {
        willThrow(new MailSendException("hong@example.com 482913")).given(mails).send(any());
        listener.onIssued(event(null));
        reset(mails);
        willThrow(new IllegalStateException("482913")).given(mails).send(any());
        listener.onIssued(event(null));
        given(academies.getName(7L)).willThrow(new NotFoundException(CommonErrorCode.RESOURCE_NOT_FOUND));
        listener.onIssued(event(7L));

        assertThat(registry.counter("email.code.mail.failed").count()).isEqualTo(3);
        assertThat(output)
                .contains("reason=MailSendException", "reason=IllegalStateException", "reason=NotFoundException")
                .doesNotContain("hong@example.com", "482913");
    }

    @Test
    @DisplayName("트랜잭션 없이 낸 이벤트도 받는다")
    void receivesEventWithoutTransaction() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.registerBean(EmailCodeMailPort.class, () -> mails);
            context.registerBean(AcademyReader.class, () -> academies);
            context.registerBean(MeterRegistry.class, () -> registry);
            context.register(EmailCodeIssuedListener.class);
            context.refresh();

            context.publishEvent(event(null));

            verify(mails).send(any());
        }
    }

    private static EmailCodeIssuedEvent event(Long academyId) {
        return new EmailCodeIssuedEvent(EmailCodePurpose.PASSWORD_RESET, "hong@example.com", "482913", academyId);
    }

    private EmailCodeMail sent() {
        ArgumentCaptor<EmailCodeMail> captor = ArgumentCaptor.forClass(EmailCodeMail.class);
        verify(mails).send(captor.capture());
        return captor.getValue();
    }
}
