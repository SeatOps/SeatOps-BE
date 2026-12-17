package deachanPJ.deachan.global.error;

import deachanPJ.deachan.global.logging.TraceIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;

/** 실패 응답을 만드는 유일한 곳. 컨트롤러 예외 처리기와 시큐리티 필터가 함께 쓴다. */
@Component
@RequiredArgsConstructor
public class ErrorResponseFactory {

    private final Clock clock;
    private final JsonMapper jsonMapper;

    public GlobalApiErrorResponse create(HttpServletRequest request, ErrorCode errorCode) {
        return create(request, errorCode, errorCode.getMessage(), Map.of());
    }

    public GlobalApiErrorResponse create(
            HttpServletRequest request, ErrorCode errorCode, String message, Map<String, Object> details) {
        return new GlobalApiErrorResponse(
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS),
                errorCode.getHttpStatus().value(),
                errorCode.getCode(),
                message,
                TraceIdFilter.currentTraceId(request),
                details);
    }

    /** 컨트롤러까지 가지 못하고 필터에서 끝나는 요청(401·403)에 쓴다. */
    public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(jsonMapper.writeValueAsString(create(request, errorCode)));
    }
}
