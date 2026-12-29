package deachanPJ.deachan.global.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * 시큐리티보다 먼저 도는 첫 필터. 요청마다 traceId를 새로 만들어 로그(MDC)·응답 헤더·실패 응답에 같은 값을 쓰고,
 * 요청이 끝나면 상태와 걸린 시간을 한 줄 남긴다.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    private static final String TRACE_ID_ATTRIBUTE = TraceIdFilter.class.getName() + ".traceId";
    private static final int TRACE_ID_LENGTH = 16;

    /** /error 처리 때는 MDC가 이미 비어 있어 요청에 담아 둔 값을 쓴다. */
    public static String currentTraceId(HttpServletRequest request) {
        return (String) request.getAttribute(TRACE_ID_ATTRIBUTE);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String traceId = UUID.randomUUID().toString().replace("-", "").substring(0, TRACE_ID_LENGTH);
        long startedAt = System.nanoTime();
        // 예외가 필터 밖으로 나가면 톰캣이 나중에 500으로 바꾸므로, 끝까지 간 경우에만 응답 상태를 믿는다
        boolean completed = false;

        request.setAttribute(TRACE_ID_ATTRIBUTE, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);
        MDC.put(MdcKeys.TRACE_ID, traceId);
        MDC.put(MdcKeys.METHOD, request.getMethod());
        MDC.put(MdcKeys.REQUEST_URI, request.getRequestURI());
        MDC.put(MdcKeys.CLIENT_IP, ClientIpResolver.resolve(request));
        try {
            filterChain.doFilter(request, response);
            completed = true;
        } finally {
            log.info("event=http_request_completed status={} durationMs={}",
                    completed ? response.getStatus() : HttpStatus.INTERNAL_SERVER_ERROR.value(),
                    (System.nanoTime() - startedAt) / 1_000_000);
            MDC.clear();
        }
    }
}
