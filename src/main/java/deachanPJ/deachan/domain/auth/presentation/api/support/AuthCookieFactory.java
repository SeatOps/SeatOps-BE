package deachanPJ.deachan.domain.auth.presentation.api.support;

import deachanPJ.deachan.domain.auth.domain.model.AuthTokenPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

/** 리프레시 토큰 쿠키를 만드는 유일한 곳. 지우는 쿠키도 속성이 같아야 브라우저가 같은 쿠키로 본다. */
@Component
public class AuthCookieFactory {

    public static final String REFRESH_TOKEN = "refreshToken";

    private static final String PATH = "/api/auth";

    private final boolean secure;

    public AuthCookieFactory(@Value("${app.auth.cookie-secure}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie refreshToken(String token) {
        return build(token, AuthTokenPolicy.REFRESH_TTL);
    }

    public ResponseCookie expired() {
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_TOKEN, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}
