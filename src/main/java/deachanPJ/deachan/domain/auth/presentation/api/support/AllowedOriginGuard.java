package deachanPJ.deachan.domain.auth.presentation.api.support;

import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ForbiddenException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.net.URI;

/**
 * CSRF 방어. 쿠키는 브라우저가 알아서 붙이므로, 쿠키로 판단하는 API는 우리 프론트에서 온 요청인지 확인한다.
 * 허용 목록은 CORS와 같은 설정(CORS_ALLOWED_ORIGINS)을 쓴다. Origin이 없을 때만 Referer를 보고, 둘 다 없으면 거절한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AllowedOriginGuard {

    private final CorsConfigurationSource corsConfigurationSource;

    /** @throws ForbiddenException 허용한 주소에서 온 요청이 아닐 때 */
    public void verify(HttpServletRequest request) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin == null) {
            origin = originOf(request.getHeader(HttpHeaders.REFERER));
        }
        CorsConfiguration cors = corsConfigurationSource.getCorsConfiguration(request);
        if (origin == null || cors == null || cors.checkOrigin(origin) == null) {
            log.warn("event=auth_origin_rejected reason={}", origin == null ? "MISSING" : "NOT_ALLOWED");
            throw new ForbiddenException(CommonErrorCode.FORBIDDEN);
        }
    }

    private String originOf(String referer) {
        if (referer == null) {
            return null;
        }
        try {
            URI uri = URI.create(referer);
            return uri.getHost() == null ? null : uri.getScheme() + "://" + uri.getAuthority();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
