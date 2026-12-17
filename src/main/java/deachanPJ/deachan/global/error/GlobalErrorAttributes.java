package deachanPJ.deachan.global.error;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.webmvc.error.DefaultErrorAttributes;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 컨트롤러 밖(필터·방화벽·톰캣)에서 난 오류는 Spring Boot의 /error 가 응답한다.
 * 그 응답도 GlobalApiErrorResponse 모양으로 맞춘다.
 */
@Component
@RequiredArgsConstructor
public class GlobalErrorAttributes extends DefaultErrorAttributes {

    private final ErrorResponseFactory errorResponseFactory;

    @Override
    public Map<String, Object> getErrorAttributes(WebRequest webRequest, ErrorAttributeOptions options) {
        HttpServletRequest request = ((ServletWebRequest) webRequest).getRequest();
        int status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer code ? code : 500;
        GlobalApiErrorResponse error = errorResponseFactory.create(request, CommonErrorCode.fromStatus(status));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", error.timestamp());
        body.put("status", error.status());
        body.put("code", error.code());
        body.put("message", error.message());
        body.put("traceId", error.traceId());
        body.put("details", error.details());
        return body;
    }
}
