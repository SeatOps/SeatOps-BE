package deachanPJ.deachan.domain.handler;

import deachanPJ.deachan.domain.jwt.service.JwtService;
import deachanPJ.deachan.domain.util.JWTUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Qualifier("SocialSuccessHandler")
public class SocialSuccessHandler implements AuthenticationSuccessHandler {

    private final JwtService jwtService;

    public SocialSuccessHandler(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException, IOException {

        // 유저 정보 추출
        String username =  authentication.getName();

        // SimpleGrantedAuthority로 넣었으므로 "GUEST" 또는 "USER" 등이 나옵니다.
        String role = authentication.getAuthorities().iterator().next().getAuthority();

        // JWT(Refresh) 발급
        // 코드에서 "ROLE_"을 붙여주므로 JWT 내부에는 "ROLE_GUEST" 등이 저장됩니다.
        String refreshToken = JWTUtil.createJWT(username, "ROLE_" + role, false);

        // 발급한 Refresh DB 테이블 저장 (Refresh whitelist)
        jwtService.addRefresh(username, refreshToken);

        // 4. [핵심 수정 부분] ResponseCookie를 사용하여 SameSite=None과 Secure 설정을 적용합니다.
        // 이 설정이 있어야만 도메인이 다른 프론트엔드(Netlify)에서 쿠키를 인식하고 서버로 다시 보낼 수 있습니다.
        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(true)     // HTTPS 환경이므로 필수 설정
                .path("/")
                .maxAge(300)      // 5분 (300초)
                .sameSite("None")  // 크로스 도메인 간 쿠키 전송을 허용하는 핵심 설정
                .build();

        // 헤더에 쿠키 추가 (기존 response.addCookie 대신 이 방식을 사용합니다.)
        response.addHeader("Set-Cookie", refreshCookie.toString());
        // 프론트 주소, 프론트에서 해당 이름으로 리프레쉬를 cookie를 받고 백엔드한테 header 값으로 보내달라는 요청을 보내는 페이지를 만들어야함

        // 5. 권한에 따른 리다이렉트 처리 (프론트 요청에 따라 모두 /cookie로 통일)
        // GUEST는 프론트엔드 cookie 페이지에서 termcondition으로 토스하게 됩니다.
        response.sendRedirect("https://sidaewontest.netlify.app/cookie");
    }
}
