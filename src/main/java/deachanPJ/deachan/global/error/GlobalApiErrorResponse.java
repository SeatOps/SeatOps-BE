package deachanPJ.deachan.global.error;

import java.time.LocalDateTime;
import java.util.Map;

/** 모든 실패 응답의 모양. 추가 자료가 없으면 details는 빈 객체다. */
public record GlobalApiErrorResponse(
        LocalDateTime timestamp,
        int status,
        String code,
        String message,
        String traceId,
        Map<String, Object> details
) {

    public GlobalApiErrorResponse {
        details = details == null ? Map.of() : details;
    }
}
