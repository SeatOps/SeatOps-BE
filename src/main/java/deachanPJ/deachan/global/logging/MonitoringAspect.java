package deachanPJ.deachan.global.logging;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 트랜잭션보다 바깥에서 재서 커밋에 걸린 시간과 커밋 실패까지 포함한다. */
@Slf4j
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
@RequiredArgsConstructor
public class MonitoringAspect {

    private final MeterRegistry meterRegistry;

    @Around("@annotation(monitored)")
    public Object record(ProceedingJoinPoint joinPoint, Monitored monitored) throws Throwable {
        long startedAt = System.nanoTime();
        String outcome = "success";
        String exception = "none";
        try {
            return joinPoint.proceed();
        } catch (Throwable e) {
            outcome = "failure";
            exception = e.getClass().getSimpleName();
            throw e;
        } finally {
            recordSafely(Duration.ofNanos(System.nanoTime() - startedAt), monitored, outcome, exception);
        }
    }

    /** 메트릭 기록이 실패해도 요청 결과는 바꾸지 않는다. */
    private void recordSafely(Duration elapsed, Monitored monitored, String outcome, String exception) {
        try {
            Timer.builder(monitored.name())
                    .description(monitored.description())
                    .tag("domain", monitored.domain())
                    .tag("action", monitored.action())
                    .tag("outcome", outcome)
                    .tag("exception", exception)
                    .publishPercentiles(0.5, 0.9, 0.95, 0.99)
                    .register(meterRegistry)
                    .record(elapsed);
        } catch (RuntimeException e) {
            log.warn("event=metric_record_failed metric={} reason={}",
                    monitored.name(), e.getClass().getSimpleName());
        }
    }
}
