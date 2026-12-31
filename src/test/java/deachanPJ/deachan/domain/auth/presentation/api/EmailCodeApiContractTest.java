package deachanPJ.deachan.domain.auth.presentation.api;

import deachanPJ.deachan.domain.auth.application.usecase.EmailCodeUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.SendEmailCodeCommand;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.exception.EmailCodeLimitException;
import deachanPJ.deachan.domain.user.domain.exception.UserErrorCode;
import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.global.error.DomainException;
import deachanPJ.deachan.global.error.ForbiddenException;
import deachanPJ.deachan.global.error.ServiceUnavailableException;
import deachanPJ.deachan.global.error.UnauthorizedException;
import deachanPJ.deachan.global.error.ValidationException;
import deachanPJ.deachan.global.security.Role;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EmailCodeController.class)
class EmailCodeApiContractTest extends WebMvcTestSupport {

    private static final String SEND = "/api/auth/email-codes";
    private static final String VERIFY = "/api/auth/email-codes/verify";
    private static final String FIND = "{\"purpose\":\"FIND_LOGIN_ID\",\"email\":\"hong@example.com\"}";
    private static final String CHECK =
            "{\"purpose\":\"SIGNUP\",\"email\":\"hong@example.com\",\"code\":\"482913\"}";

    @MockitoBean
    private EmailCodeUseCase emailCodeUseCase;

    @Test
    @DisplayName("비로그인 발송은 202와 유효 시간만 돌려준다")
    void send_202() throws Exception {
        perform(json(SEND, FIND))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$", aMapWithSize(1)))
                .andExpect(jsonPath("$.expiresInSeconds").value(300));

        assertLoginInfo(null, null, null);
    }

    @Test
    void send_brokenToken_202() throws Exception {
        perform(json(SEND, FIND).header("Authorization", bearer("broken-token")))
                .andExpect(status().isAccepted());

        assertLoginInfo(null, null, null);
    }

    @Test
    void send_passesLoginUser() throws Exception {
        perform(json(SEND, "{\"purpose\":\"CHANGE_EMAIL\",\"email\":\"new@example.com\"}")
                .header("Authorization", bearer(tokens.student(72, 7))))
                .andExpect(status().isAccepted());

        assertLoginInfo(72L, Role.STUDENT, 7L);
        verifyNoInteractions(accountStatusRepository);
    }

    @Test
    void send_switchedSuperAdmin_keepsRole() throws Exception {
        perform(json(SEND, FIND).header("Authorization", bearer(tokens.switchedSuperAdmin(1, 7))))
                .andExpect(status().isAccepted());

        assertLoginInfo(1L, Role.SUPER_ADMIN, 7L);
    }

    @Test
    void verify_brokenToken_200() throws Exception {
        perform(json(VERIFY, CHECK).header("Authorization", bearer("broken-token")))
                .andExpect(status().isOk());
    }

    @Test
    void send_400() throws Exception {
        String tooLong = "a".repeat(64) + "@" + "b".repeat(32) + ".com";
        for (String body : List.of(
                "{}",
                "{\"purpose\":\"FIND_LOGIN_ID\",\"email\":\"abc\"}",
                "{\"purpose\":\"FIND_LOGIN_ID\",\"email\":\"a@x.com,b@y.com\"}",
                "{\"purpose\":\"FIND_LOGIN_ID\",\"email\":\"" + tooLong + "\"}",
                "{\"purpose\":\"PASSWORD_RESET\",\"email\":\"a@x.com\",\"username\":\"" + "u".repeat(31) + "\"}",
                "{\"purpose\":\"OTHER\",\"email\":\"a@x.com\"}")) {
            perform(json(SEND, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }

        verifyNoInteractions(emailCodeUseCase);
    }

    @Test
    void send_failures() throws Exception {
        Map<DomainException, Integer> failures = Map.of(
                new UnauthorizedException(CommonErrorCode.UNAUTHORIZED), 401,
                new ForbiddenException(CommonErrorCode.FORBIDDEN), 403,
                new ForbiddenException(CommonErrorCode.ACCOUNT_SUSPENDED), 403,
                new ForbiddenException(CommonErrorCode.ACADEMY_SUSPENDED), 403,
                new ConflictException(UserErrorCode.EMAIL_DUPLICATED), 409,
                new EmailCodeLimitException(AuthErrorCode.TOO_MANY_REQUESTS), 429,
                new EmailCodeLimitException(AuthErrorCode.DAILY_LIMIT_EXCEEDED), 429,
                new ServiceUnavailableException(AuthErrorCode.AUTH_UNAVAILABLE, new IllegalStateException()), 503);
        for (var failure : failures.entrySet()) {
            willThrow(failure.getKey()).given(emailCodeUseCase).send(any());

            perform(json(SEND, FIND))
                    .andExpect(status().is(failure.getValue()))
                    .andExpect(jsonPath("$.code").value(failure.getKey().getErrorCode().getCode()))
                    .andExpect(jsonPath("$.message").value(failure.getKey().getMessage()));
        }
    }

    @Test
    void verify_200() throws Exception {
        given(emailCodeUseCase.verify(any(), anyString(), anyString())).willReturn(212);

        perform(json(VERIFY, CHECK))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(2)))
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.expiresInSeconds").value(212));
    }

    @Test
    void verify_400() throws Exception {
        for (String body : List.of(
                CHECK.replace("482913", "12345"), CHECK.replace("482913", "1234567"),
                CHECK.replace("482913", "12a456"), CHECK.replace("482913", ""),
                CHECK.replace("hong@example.com", "abc"), CHECK.replace("SIGNUP", "OTHER"))) {
            perform(json(VERIFY, body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }

        verifyNoInteractions(emailCodeUseCase);
    }

    @Test
    void verify_failures() throws Exception {
        Map<DomainException, Integer> failures = Map.of(
                new ValidationException(AuthErrorCode.INVALID_EMAIL_CODE), 400,
                new EmailCodeLimitException(AuthErrorCode.TOO_MANY_ATTEMPTS), 429,
                new ServiceUnavailableException(AuthErrorCode.AUTH_UNAVAILABLE, new IllegalStateException()), 503);
        for (var failure : failures.entrySet()) {
            willThrow(failure.getKey()).given(emailCodeUseCase).verify(any(), anyString(), anyString());

            perform(json(VERIFY, CHECK))
                    .andExpect(status().is(failure.getValue()))
                    .andExpect(jsonPath("$.code").value(failure.getKey().getErrorCode().getCode()))
                    .andExpect(jsonPath("$.message").value(failure.getKey().getMessage()));
        }
    }

    private void assertLoginInfo(Long userId, Role role, Long academyId) {
        ArgumentCaptor<SendEmailCodeCommand> captor = ArgumentCaptor.forClass(SendEmailCodeCommand.class);
        verify(emailCodeUseCase).send(captor.capture());
        assertThat(captor.getValue().userId()).isEqualTo(userId);
        assertThat(captor.getValue().role()).isEqualTo(role);
        assertThat(captor.getValue().academyId()).isEqualTo(academyId);
    }

    private static MockHttpServletRequestBuilder json(String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request);
    }
}
