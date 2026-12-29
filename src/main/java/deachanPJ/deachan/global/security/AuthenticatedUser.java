package deachanPJ.deachan.global.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/** SecurityContextHolder에서 LoginUser를 꺼내는 유일한 곳. 서비스는 쓰지 않고 값을 인자로 받는다. */
public final class AuthenticatedUser {

    private AuthenticatedUser() {
    }

    public static Optional<LoginUser> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof LoginUser user
                ? Optional.of(user)
                : Optional.empty();
    }
}
