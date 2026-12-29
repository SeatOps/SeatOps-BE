package deachanPJ.deachan.global.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class ProdLogFormatTest {

    static class EmptyApplication {
    }

    @AfterEach
    void restoreReadableFormat() {
        MDC.clear();
        start("test");
    }

    @Test
    @DisplayName("prod 로그는 traceId를 담은 한 줄 JSON이다")
    void prodWritesJson(CapturedOutput output) {
        start("prod");
        MDC.put(MdcKeys.TRACE_ID, "8f3a2c1e9b7d4a10");
        LoggerFactory.getLogger("format-test").warn("event=format_checked reason=TEST");

        String line = output.getOut().lines().filter(l -> l.contains("format_checked")).findFirst().orElseThrow();
        JsonNode json = JsonMapper.shared().readTree(line);

        assertThat(json.get("message").asString()).isEqualTo("event=format_checked reason=TEST");
        assertThat(json.get("level").asString()).isEqualTo("WARN");
        assertThat(json.get(MdcKeys.TRACE_ID).asString()).isEqualTo("8f3a2c1e9b7d4a10");
    }

    /** 로그 설정만 읽도록 빈 앱을 띄웠다 닫는다. */
    private void start(String profile) {
        new SpringApplicationBuilder(EmptyApplication.class)
                .web(WebApplicationType.NONE).profiles(profile).run().close();
    }
}
