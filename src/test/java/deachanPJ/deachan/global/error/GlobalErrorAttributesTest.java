package deachanPJ.deachan.global.error;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalErrorAttributesTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-06T04:30:00.123Z"), ZoneId.of("Asia/Seoul"));
    private final GlobalErrorAttributes errorAttributes =
            new GlobalErrorAttributes(new ErrorResponseFactory(clock, JsonMapper.shared()));

    @Test
    @DisplayName("컨트롤러 밖에서 난 오류도 같은 모양이고 예외 정보는 넣지 않는다")
    void sameShape() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 400);
        request.setAttribute(RequestDispatcher.ERROR_EXCEPTION, new IllegalStateException("내부 정보"));

        Map<String, Object> body = errorAttributes.getErrorAttributes(
                new ServletWebRequest(request), ErrorAttributeOptions.defaults());

        assertThat(body).containsOnlyKeys("timestamp", "status", "code", "message", "traceId", "details")
                .containsEntry("timestamp", LocalDateTime.of(2026, 12, 6, 13, 30, 0))
                .containsEntry("status", 400)
                .containsEntry("code", "INVALID_INPUT");
        assertThat(body.toString()).doesNotContain("내부 정보");
    }
}
