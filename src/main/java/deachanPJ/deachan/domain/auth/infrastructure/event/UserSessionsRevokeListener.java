package deachanPJ.deachan.domain.auth.infrastructure.event;

import deachanPJ.deachan.domain.auth.application.service.AuthMetrics;
import deachanPJ.deachan.domain.auth.application.usecase.UserSessionsRevokeRequested;
import deachanPJ.deachan.domain.auth.domain.repository.RefreshSessionPort;
import deachanPJ.deachan.global.config.AsyncConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 정지·역할 변경 등이 커밋된 뒤 세션을 끊는다. 실패해도 이미 저장된 변경은 되돌리지 않는다.
 * 끊지 못한 세션도 재발급할 때 DB의 상태와 역할을 다시 읽으므로, 정지된 사용자가 새 토큰을 받지는 못한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserSessionsRevokeListener {

    private final RefreshSessionPort refreshSessionPort;
    private final AuthMetrics metrics;

    @Async(AsyncConfig.EVENT_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRequested(UserSessionsRevokeRequested event) {
        try {
            refreshSessionPort.revokeAll(event.userIds());
            log.info("event=auth_sessions_revoked userCount={}", event.userIds().size());
        } catch (RuntimeException e) {
            metrics.sessionRevokeFailed();
            log.warn("event=auth_sessions_revoke_failed userIds={} reason={}",
                    event.userIds(), e.getClass().getSimpleName());
        }
    }
}
