package deachanPJ.deachan.global.error;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BindException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(new ErrorResponseFactory(Clock.systemUTC(), JsonMapper.shared()));

    @Test
    @DisplayName("클래스에 붙인 검증 오류도 빠뜨리지 않고 field 없이 담는다")
    void includesGlobalErrors() {
        BindException e = new BindException(new Object(), "request");
        e.reject("period", "종료 시각은 시작 시각보다 늦어야 합니다");

        GlobalApiErrorResponse body = handler.handleBind(e, new MockHttpServletRequest()).getBody();

        assertThat(body.details()).isEqualTo(
                Map.of("errors", List.of(new InvalidField(null, "종료 시각은 시작 시각보다 늦어야 합니다"))));
    }

    @Test
    @DisplayName("details에 null을 넘겨도 응답은 빈 객체다")
    void nullDetails() {
        ConflictException e = new ConflictException(CommonErrorCode.INVALID_INPUT, "문구", null);

        assertThat(handler.handleDomain(e, new MockHttpServletRequest()).getBody().details()).isEmpty();
    }
}
