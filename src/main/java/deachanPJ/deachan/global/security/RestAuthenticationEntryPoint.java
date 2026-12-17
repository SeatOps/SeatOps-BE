package deachanPJ.deachan.global.security;

import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ErrorResponseFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;

/** 401. 토큰이 없거나 무효인데 로그인이 필요한 API를 불렀을 때. 자세한 이유는 로그에만 남긴다. */
@Slf4j
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ErrorResponseFactory errorResponseFactory;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        Object failure = request.getAttribute(JwtAuthenticationFilter.FAILURE_ATTRIBUTE);
        log.warn("event=security_authentication_rejected reason={}", failure == null ? TokenFailure.MISSING : failure);
        errorResponseFactory.write(request, response, CommonErrorCode.UNAUTHORIZED);
    }
}
