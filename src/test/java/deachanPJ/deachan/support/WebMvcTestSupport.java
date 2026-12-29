package deachanPJ.deachan.support;

import deachanPJ.deachan.global.config.ClockConfig;
import deachanPJ.deachan.global.error.ErrorResponseFactory;
import deachanPJ.deachan.global.security.AccountStatusRepository;
import deachanPJ.deachan.global.security.AccountStatusRepository.AccountStatus;
import deachanPJ.deachan.global.security.JwtTokenProvider;
import deachanPJ.deachan.global.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

/**
 * 컨트롤러 계약 테스트의 부모. 하위 클래스에 @WebMvcTest(대상Controller.class)를 붙이고 UseCase는 @MockitoBean으로 바꾼다.
 * 실제와 같은 시큐리티·실패 응답이 적용되고, 사용자와 학원은 정지되지 않은 상태로 시작한다.
 */
@ActiveProfiles("test")
@Import({SecurityConfig.class, JwtTokenProvider.class, ErrorResponseFactory.class, ClockConfig.class})
public abstract class WebMvcTestSupport {

    @Autowired
    protected MockMvc mockMvc;

    @MockitoBean
    protected AccountStatusRepository accountStatusRepository;

    protected TestTokenIssuer tokens;

    @Autowired
    void setSecretKey(@Value("${app.jwt.secret-key}") String secretKey) {
        tokens = new TestTokenIssuer(secretKey);
    }

    @BeforeEach
    void notSuspended() {
        given(accountStatusRepository.findStatus(any(), any()))
                .willReturn(Optional.of(new AccountStatus(false, false)));
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }
}
