package deachanPJ.deachan.global.security;

import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ForbiddenException;
import deachanPJ.deachan.global.error.UnauthorizedException;
import deachanPJ.deachan.global.security.AccountStatusRepository.AccountStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Set;

/**
 * 액세스 토큰은 정지된 뒤에도 만료 전까지 유효하다. 그래서 데이터를 바꾸는 요청만 DB에서 상태를 한 번 더 본다.
 * 조회는 토큰만 믿는다.
 */
@Component
@RequiredArgsConstructor
public class WriteStatusInterceptor implements HandlerInterceptor {

    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private final AccountStatusRepository accountStatusRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (WRITE_METHODS.contains(request.getMethod()) && !isPublic(handler)) {
            AuthenticatedUser.find().ifPresent(this::requireNotSuspended);
        }
        return true;
    }

    private boolean isPublic(Object handler) {
        return handler instanceof HandlerMethod method && method.hasMethodAnnotation(PermitAllEndpoint.class);
    }

    private void requireNotSuspended(LoginUser user) {
        // 탈퇴하면 행이 지워진다. 남은 토큰은 로그인하지 않은 것과 같게 다룬다
        AccountStatus status = accountStatusRepository.findStatus(user.userId(), user.academyId())
                .orElseThrow(() -> new UnauthorizedException(CommonErrorCode.UNAUTHORIZED));
        if (status.userSuspended()) {
            throw new ForbiddenException(CommonErrorCode.ACCOUNT_SUSPENDED);
        }
        if (status.academySuspended()) {
            throw new ForbiddenException(CommonErrorCode.ACADEMY_SUSPENDED);
        }
    }
}
