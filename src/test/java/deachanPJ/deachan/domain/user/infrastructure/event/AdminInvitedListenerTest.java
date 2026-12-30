package deachanPJ.deachan.domain.user.infrastructure.event;

import deachanPJ.deachan.domain.user.application.usecase.AdminInvitedEvent;
import deachanPJ.deachan.domain.user.domain.repository.InvitationMailPort;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

class AdminInvitedListenerTest {

    @Test
    void onInvited_countsNonMailException() {
        InvitationMailPort port = mock(InvitationMailPort.class);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        doThrow(new IllegalStateException("template")).when(port).send(any());

        new AdminInvitedListener(port, registry).onInvited(
                new AdminInvitedEvent(1L, "대찬학원", "김원장", "ytadmin", "admin@example.com", "t"));

        assertThat(registry.counter("admin.invitation.mail.failed").count()).isEqualTo(1.0);
    }

    @Test
    void onInvited_countsAndSwallowsMailException() {
        InvitationMailPort port = mock(InvitationMailPort.class);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        doThrow(new MailSendException("admin@example.com")).when(port).send(any());

        assertThatCode(() -> new AdminInvitedListener(port, registry).onInvited(
                new AdminInvitedEvent(1L, "대찬학원", "김원장", "ytadmin", "admin@example.com", "t")))
                .doesNotThrowAnyException();
        assertThat(registry.counter("admin.invitation.mail.failed").count()).isEqualTo(1.0);
    }
}
