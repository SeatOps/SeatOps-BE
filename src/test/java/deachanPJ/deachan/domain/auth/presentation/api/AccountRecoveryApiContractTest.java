package deachanPJ.deachan.domain.auth.presentation.api;

import deachanPJ.deachan.domain.auth.application.usecase.AccountRecoveryUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.FoundAccount;
import deachanPJ.deachan.domain.auth.application.usecase.ResetPasswordCommand;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.exception.EmailCodeLimitException;
import deachanPJ.deachan.global.error.DomainException;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.global.error.ServiceUnavailableException;
import deachanPJ.deachan.global.error.ValidationException;
import deachanPJ.deachan.support.WebMvcTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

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

@WebMvcTest(AccountRecoveryController.class)
class AccountRecoveryApiContractTest extends WebMvcTestSupport {

    private static final String FIND = "/api/auth/find-login-id";
    private static final String RESET = "/api/auth/password-reset";
    private static final String FIND_BODY = "{\"email\":\"hong@example.com\",\"code\":\"482913\"}";
    private static final String RESET_BODY = "{\"username\":\"hong123\",\"email\":\"hong@example.com\","
            + "\"code\":\"482913\",\"newPassword\":\"newpass123\"}";

    @MockitoBean
    private AccountRecoveryUseCase accountRecoveryUseCase;

    @Test
    @DisplayName("비로그인 아이디 찾기는 200과 계정 목록")
    void find_200() throws Exception {
        given(accountRecoveryUseCase.findLoginIds("hong@example.com", "482913"))
                .willReturn(List.of(new FoundAccount("hong123", "영통")));

        mockMvc.perform(json(FIND, FIND_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(1)))
                .andExpect(jsonPath("$.accounts[0]", aMapWithSize(2)))
                .andExpect(jsonPath("$.accounts[0].username").value("hong123"))
                .andExpect(jsonPath("$.accounts[0].academyName").value("영통"));
    }

    @Test
    @DisplayName("깨진 토큰이 있어도 재설정은 204")
    void reset_204() throws Exception {
        mockMvc.perform(json(RESET, RESET_BODY).header("Authorization", bearer("broken-token")))
                .andExpect(status().isNoContent());

        verify(accountRecoveryUseCase).resetPassword(
                new ResetPasswordCommand("hong123", "hong@example.com", "482913", "newpass123"));
    }

    @Test
    @DisplayName("정지 계정 토큰이 있어도 상태를 확인하지 않고 204")
    void reset_skipsStatusCheck() throws Exception {
        mockMvc.perform(json(RESET, RESET_BODY).header("Authorization", bearer(tokens.student(72, 7))))
                .andExpect(status().isNoContent());

        verifyNoInteractions(accountStatusRepository);
    }

    @Test
    void invalidInput_400() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                json(FIND, "{}"),
                json(FIND, FIND_BODY.replace("482913", "12345")),
                json(FIND, FIND_BODY.replace("hong@example.com", "abc")),
                json(RESET, "{}"),
                json(RESET, RESET_BODY.replace("hong123", "hong 123")),
                json(RESET, RESET_BODY.replace("482913", "12345")),
                json(RESET, RESET_BODY.replace("hong@example.com", "abc")),
                json(RESET, RESET_BODY.replace("newpass123", "12345678")),
                json(RESET, RESET_BODY.replace("newpass123", "pass123")),
                json(RESET, RESET_BODY.replace("newpass123", "pass1234/")),
                json(RESET, RESET_BODY.replace("hong123", "u".repeat(31))),
                json(RESET, RESET_BODY.replace("newpass123", "password")),
                json(RESET, RESET_BODY.replace("newpass123", "pass 1234")),
                json(RESET, RESET_BODY.replace("newpass123", "a1".repeat(11))))) {
            mockMvc.perform(request)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }

        verifyNoInteractions(accountRecoveryUseCase);
    }

    @Test
    void failures() throws Exception {
        List<DomainException> failures = List.of(
                new ValidationException(AuthErrorCode.INVALID_EMAIL_CODE),
                new NotFoundException(AuthErrorCode.MEMBER_NOT_FOUND),
                new EmailCodeLimitException(AuthErrorCode.TOO_MANY_ATTEMPTS),
                new ServiceUnavailableException(AuthErrorCode.AUTH_UNAVAILABLE, new IllegalStateException()));
        for (DomainException failure : failures) {
            willThrow(failure).given(accountRecoveryUseCase).findLoginIds(anyString(), anyString());
            willThrow(failure).given(accountRecoveryUseCase).resetPassword(any());

            for (MockHttpServletRequestBuilder request : List.of(json(FIND, FIND_BODY), json(RESET, RESET_BODY))) {
                mockMvc.perform(request)
                        .andExpect(status().is(failure.getErrorCode().getHttpStatus().value()))
                        .andExpect(jsonPath("$.code").value(failure.getErrorCode().getCode()))
                        .andExpect(jsonPath("$.message").value(failure.getMessage()));
            }
        }
    }

    private static MockHttpServletRequestBuilder json(String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
