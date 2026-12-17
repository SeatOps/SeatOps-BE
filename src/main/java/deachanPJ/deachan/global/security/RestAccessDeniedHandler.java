package deachanPJ.deachan.global.security;

import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ErrorResponseFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/** 403. 로그인은 했지만 역할이 맞지 않을 때. 권한을 넘보는 시도일 수 있어 보안 이벤트로 남긴다. */
@Slf4j
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ErrorResponseFactory errorResponseFactory;

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        log.warn("event=security_access_denied uri={} role={}",
                request.getRequestURI(), AuthenticatedUser.find().map(LoginUser::role).orElse(null));
        errorResponseFactory.write(request, response, CommonErrorCode.FORBIDDEN);
    }
}
