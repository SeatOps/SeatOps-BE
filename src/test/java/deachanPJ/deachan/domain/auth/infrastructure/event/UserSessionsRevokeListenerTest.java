package deachanPJ.deachan.domain.auth.infrastructure.event;

import deachanPJ.deachan.domain.auth.application.service.AuthMetrics;
import deachanPJ.deachan.domain.auth.application.usecase.UserSessionsRevokeRequested;
import deachanPJ.deachan.domain.auth.domain.repository.RefreshSessionPort;
import deachanPJ.deachan.global.config.AsyncConfig;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 커밋 뒤에만 도는지는 트랜잭션이 있어야 알 수 있어, DB 없이 가짜 트랜잭션으로 이벤트 설정만 띄운다. */
@ExtendWith(OutputCaptureExtension.class)
class UserSessionsRevokeListenerTest {

    private static final UserSessionsRevokeRequested EVENT = new UserSessionsRevokeRequested(List.of(72L, 73L));

    @Test
    @DisplayName("커밋된 뒤 다른 스레드에서 세션을 끊는다")
    void revokesAfterCommit() throws Exception {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(Config.class)) {
            RefreshSessionPort sessions = context.getBean(RefreshSessionPort.class);
            CompletableFuture<String> revokedBy = new CompletableFuture<>();
            willAnswer(call -> revokedBy.complete(Thread.currentThread().getName())).given(sessions).revokeAll(any());

            transaction(context).executeWithoutResult(status -> {
                context.publishEvent(EVENT);
                verify(sessions, never()).revokeAll(any());
            });

            assertThat(revokedBy.get(5, TimeUnit.SECONDS)).startsWith("event-");
            verify(sessions).revokeAll(List.of(72L, 73L));
        }
    }

    @Test
    @DisplayName("롤백되면 세션을 끊지 않는다")
    void ignoresRollback() {
        RefreshSessionPort sessions;
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(Config.class)) {
            sessions = context.getBean(RefreshSessionPort.class);
            transaction(context).executeWithoutResult(status -> {
                context.publishEvent(EVENT);
                status.setRollbackOnly();
            });
        }
        // 컨텍스트를 닫을 때 남은 비동기 작업이 끝나기를 기다리므로, 여기까지 왔으면 더 실행될 것이 없다
        verify(sessions, never()).revokeAll(any());
    }

    @Test
    @DisplayName("세션 끊기에 실패해도 예외를 내보내지 않고 경고와 메트릭을 남긴다")
    void recordsFailure(CapturedOutput output) {
        RefreshSessionPort sessions = mock(RefreshSessionPort.class);
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        willThrow(new IllegalStateException("redis down")).given(sessions).revokeAll(any());

        new UserSessionsRevokeListener(sessions, new AuthMetrics(registry)).onRequested(EVENT);

        assertThat(output).contains("event=auth_sessions_revoke_failed userIds=[72, 73] reason=IllegalStateException");
        assertThat(registry.get("auth.session.revoke.failed").counter().count()).isEqualTo(1);
    }

    private TransactionTemplate transaction(AnnotationConfigApplicationContext context) {
        return new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
    }

    @Configuration
    @EnableTransactionManagement
    @Import({AsyncConfig.class, UserSessionsRevokeListener.class, AuthMetrics.class})
    static class Config {

        @Bean
        RefreshSessionPort refreshSessionPort() {
            return mock(RefreshSessionPort.class);
        }

        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new AbstractPlatformTransactionManager() {
                @Override
                protected Object doGetTransaction() {
                    return new Object();
                }

                @Override
                protected void doBegin(Object transaction, TransactionDefinition definition) {
                }

                @Override
                protected void doCommit(DefaultTransactionStatus status) {
                }

                @Override
                protected void doRollback(DefaultTransactionStatus status) {
                }
            };
        }
    }
}
