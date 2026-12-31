package deachanPJ.deachan.global.config;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class AsyncConfigTest {

    void sendMail(String email) {
    }

    @Test
    @DisplayName("메일 대기열이 가득 차면 호출 스레드에서 실행하지 않고 버린다")
    void mailExecutor_discardsWhenFull(CapturedOutput output) throws Exception {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        ThreadPoolTaskExecutor executor = new AsyncConfig().mailTaskExecutor(registry);
        executor.initialize();
        CountDownLatch block = new CountDownLatch(1);
        AtomicBoolean lastRan = new AtomicBoolean();
        try {
            // 스레드 4개 + 대기열 50개
            for (int i = 0; i < 54; i++) {
                executor.execute(() -> {
                    try {
                        block.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            executor.execute(() -> lastRan.set(true));
        } finally {
            block.countDown();
            executor.shutdown();
        }

        assertThat(lastRan).isFalse();
        assertThat(registry.counter("mail.task.rejected").count()).isEqualTo(1);
        assertThat(output).contains("event=mail_task_rejected");
    }

    @Test
    @DisplayName("비동기 작업이 실패하면 약속한 형식으로 남기고 인자는 남기지 않는다")
    void logsFailureWithoutArguments(CapturedOutput output) throws Exception {
        Method method = AsyncConfigTest.class.getDeclaredMethod("sendMail", String.class);

        new AsyncConfig().getAsyncUncaughtExceptionHandler()
                .handleUncaughtException(new IllegalStateException("실패"), method, "kim@example.com");

        assertThat(output)
                .contains("event=async_task_failed task=AsyncConfigTest.sendMail reason=IllegalStateException")
                .doesNotContain("kim@example.com");
    }
}
