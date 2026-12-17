package deachanPJ.deachan.global.logging;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class MonitoringAspectTest {

    public static class Target {

        @Monitored(name = "test.duration", domain = "test", action = "run")
        public String run(boolean fail) {
            if (fail) {
                throw new IllegalStateException("실패");
            }
            return "ok";
        }
    }

    @Test
    @DisplayName("성공과 실패를 outcome·exception 태그로 나눠 기록하고 결과는 바꾸지 않는다")
    void recordsOutcome() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Target target = proxy(registry);

        assertThat(target.run(false)).isEqualTo("ok");
        assertThatThrownBy(() -> target.run(true)).isInstanceOf(IllegalStateException.class);

        assertThat(registry.get("test.duration").tags("domain", "test", "action", "run",
                "outcome", "success", "exception", "none").timer().count()).isEqualTo(1);
        assertThat(registry.get("test.duration").tags("outcome", "failure",
                "exception", "IllegalStateException").timer().count()).isEqualTo(1);
    }

    @Test
    @DisplayName("메트릭 기록이 실패해도 요청은 성공한다")
    void recordFailureIsIgnored() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        // 같은 이름을 다른 종류로 먼저 등록하면 Timer 등록이 예외를 던진다
        registry.counter("test.duration", "domain", "test", "action", "run", "outcome", "success", "exception", "none");

        assertThat(proxy(registry).run(false)).isEqualTo("ok");
    }

    @Test
    @DisplayName("메트릭 저장소가 처음부터 고장 나 있어도 요청은 성공한다")
    void brokenRegistryIsIgnored() {
        MeterRegistry broken = mock(MeterRegistry.class, invocation -> {
            throw new IllegalStateException("고장");
        });

        assertThat(proxy(broken).run(false)).isEqualTo("ok");
    }

    private Target proxy(MeterRegistry registry) {
        AspectJProxyFactory factory = new AspectJProxyFactory(new Target());
        factory.addAspect(new MonitoringAspect(registry));
        return factory.getProxy();
    }
}
