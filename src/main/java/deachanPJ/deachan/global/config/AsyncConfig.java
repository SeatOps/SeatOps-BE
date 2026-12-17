package deachanPJ.deachan.global.config;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;

/** 커밋 후 부수 작업(@TransactionalEventListener + @Async) 전용 스레드 풀. 쓰는 법은 docs/tenant-guide.md 8절. */
@Configuration
@EnableAsync
public class AsyncConfig {

    public static final String EVENT_EXECUTOR = "eventTaskExecutor";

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
