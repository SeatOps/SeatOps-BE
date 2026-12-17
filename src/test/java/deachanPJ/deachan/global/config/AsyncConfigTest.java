package deachanPJ.deachan.global.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class AsyncConfigTest {

    void sendMail(String email) {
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
