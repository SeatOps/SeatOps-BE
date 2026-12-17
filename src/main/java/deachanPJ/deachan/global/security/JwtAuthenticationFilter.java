package deachanPJ.deachan.global.security;

import deachanPJ.deachan.global.logging.MdcKeys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Authorization 헤더의 액세스 토큰을 검증해 LoginUser를 채운다. 여기서는 요청을 끊지 않는다.
 * 토큰이 없거나 무효여도 통과시키고, 로그인이 필요한 주소인지는 뒤의 인가 단계가 판단한다.
 * 빈으로 등록하면 서블릿 필터로도 한 번 더 등록되므로 SecurityConfig에서 직접 만든다.
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    static final String FAILURE_ATTRIBUTE = JwtAuthenticationFilter.class.getName() + ".failure";

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            try {
                authenticate(jwtTokenProvider.parseAccessToken(token));
            } catch (InvalidTokenException e) {
                request.setAttribute(FAILURE_ATTRIBUTE, e.getFailure());
            }
        }
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return StringUtils.hasText(token) ? token : null;
    }

    private void authenticate(LoginUser user) {
        List<SimpleGrantedAuthority> authorities = user.effectiveRoles().stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null, authorities));
        SecurityContextHolder.setContext(context);

        MDC.put(MdcKeys.USER_ID, String.valueOf(user.userId()));
        if (user.academyId() != null) {
            MDC.put(MdcKeys.ACADEMY_ID, String.valueOf(user.academyId()));
        }
    }
}
