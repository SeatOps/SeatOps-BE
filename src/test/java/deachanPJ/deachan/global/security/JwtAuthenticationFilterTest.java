package deachanPJ.deachan.global.security;

import deachanPJ.deachan.support.TestTokenIssuer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTest {

    private static final String SECRET = "unit-test-jwt-secret-key-0123456789-abcdef";

    private final TestTokenIssuer tokens = new TestTokenIssuer(SECRET);
    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(new JwtTokenProvider(SECRET, Clock.systemUTC()));

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    @DisplayName("학원을 전환하지 않은 슈퍼어드민에게는 ACADEMY_ADMIN 권한이 붙지 않는다")
    void superAdminWithoutAcademy() throws Exception {
        assertThat(authoritiesOf(tokens.superAdmin(1))).containsExactly("ROLE_SUPER_ADMIN");
    }

    @Test
    @DisplayName("학원을 전환한 슈퍼어드민만 ACADEMY_ADMIN 권한을 함께 가진다")
    void onlySwitchedSuperAdminGetsAcademyAdmin() throws Exception {
        assertThat(authoritiesOf(tokens.switchedSuperAdmin(1, 7)))
                .containsExactlyInAnyOrder("ROLE_SUPER_ADMIN", "ROLE_ACADEMY_ADMIN");
        assertThat(authoritiesOf(tokens.academyAdmin(71, 7))).containsExactly("ROLE_ACADEMY_ADMIN");
        assertThat(authoritiesOf(tokens.student(72, 7))).containsExactly("ROLE_STUDENT");
    }

    private List<String> authoritiesOf(String token) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).toList();
    }
}
