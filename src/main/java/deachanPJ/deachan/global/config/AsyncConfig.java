package deachanPJ.deachan.global.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;

/** 커밋 후 부수 작업(@TransactionalEventListener + @Async) 전용 스레드 풀. 쓰는 법은 docs/tenant-guide.md 8절. */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    public static final String EVENT_EXECUTOR = "eventTaskExecutor";

    /** 메일이 밀려도 로그아웃 처리 같은 다른 작업이 안 밀리게 분리 */
    public static final String MAIL_EXECUTOR = "mailTaskExecutor";

    @Bean(MAIL_EXECUTOR)
    public ThreadPoolTaskExecutor mailTaskExecutor(MeterRegistry registry) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("mail-");
        // SMTP가 느려도 대기 중인 번호가 유효 시간(5분) 안에 나가는 크기
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(50);
        // 요청 스레드가 대신 보내면 응답 속도로 가입 여부가 드러나므로 버리고 기록만 남김
        Counter rejected = registry.counter("mail.task.rejected");
        executor.setRejectedExecutionHandler((task, pool) -> {
            rejected.increment();
            log.warn("event=mail_task_rejected");
        });
        executor.setTaskDecorator(copyMdc());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        return executor;
    }

    @Bean(EVENT_EXECUTOR)
    public ThreadPoolTaskExecutor eventTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("event-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        // 가득 차면 버리지 않고 요청 스레드가 직접 처리한다
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setTaskDecorator(copyMdc());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        return executor;
    }

    /** 비동기 작업의 예외는 받아 줄 곳이 없어 여기서 남긴다. 인자에는 개인정보가 있을 수 있어 남기지 않는다. */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (e, method, params) -> log.error("event=async_task_failed task={}.{} reason={}",
                method.getDeclaringClass().getSimpleName(), method.getName(), e.getClass().getSimpleName(), e);
    }

    /** 비동기 로그에도 요청의 traceId·userId가 남게 한다. */
    private TaskDecorator copyMdc() {
        return task -> {
            Map<String, String> caller = MDC.getCopyOfContextMap();
            return () -> {
                Map<String, String> previous = MDC.getCopyOfContextMap();
                restore(caller);
                try {
                    task.run();
                } finally {
                    restore(previous);
                }
            };
        };
    }

    private void restore(Map<String, String> context) {
        if (context == null) {
            MDC.clear();
        } else {
            MDC.setContextMap(context);
        }
    }
}
