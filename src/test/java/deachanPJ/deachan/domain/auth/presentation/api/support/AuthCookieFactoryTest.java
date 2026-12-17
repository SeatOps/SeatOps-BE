package deachanPJ.deachan.domain.auth.presentation.api.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AuthCookieFactoryTest {

    @Test
    @DisplayName("운영 설정이면 발급하는 쿠키와 지우는 쿠키 모두 Secure가 붙는다")
    void secure() {
        AuthCookieFactory factory = new AuthCookieFactory(true);

        assertThat(factory.refreshToken("token").isSecure()).isTrue();
        assertThat(factory.expired().isSecure()).isTrue();
    }
}
