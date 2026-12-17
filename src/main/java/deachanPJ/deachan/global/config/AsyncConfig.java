package deachanPJ.deachan.global.config;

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
