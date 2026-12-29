package deachanPJ.deachan.domain.auth.application.service;

import deachanPJ.deachan.domain.auth.domain.model.RotationResult;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * 인증 KPI. Prometheus 이름은 auth_login_total, auth_refresh_total, auth_session_revoke_failed_total 이다.
 * 한 번도 일어나지 않은 결과도 0으로 보이게 시작할 때 모두 등록한다.
 */
@Component
public class AuthMetrics {

    private final Counter loginSuccess;
    private final Counter loginFail;
    private final Counter loginLocked;
    private final Counter refreshRotated;
    private final Counter refreshMissing;
    private final Counter refreshReuse;
    private final Counter sessionRevokeFailed;

    public AuthMetrics(MeterRegistry registry) {
        loginSuccess = registry.counter("auth.login", "outcome", "success");
        loginFail = registry.counter("auth.login", "outcome", "fail");
        loginLocked = registry.counter("auth.login", "outcome", "locked");
        refreshRotated = registry.counter("auth.refresh", "outcome", "rotated");
        refreshMissing = registry.counter("auth.refresh", "outcome", "missing");
        refreshReuse = registry.counter("auth.refresh", "outcome", "reuse");
        sessionRevokeFailed = registry.counter("auth.session.revoke.failed");
    }

    public void loginSucceeded() {
        loginSuccess.increment();
    }

    public void loginFailed() {
        loginFail.increment();
    }

    public void loginLocked() {
        loginLocked.increment();
    }

    public void refreshed(RotationResult result) {
        switch (result) {
            case ROTATED -> refreshRotated.increment();
            case SESSION_MISSING -> refreshMissing.increment();
            case REUSE_DETECTED -> refreshReuse.increment();
        }
    }

    public void sessionRevokeFailed() {
        sessionRevokeFailed.increment();
    }
}
