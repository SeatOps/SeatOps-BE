package deachanPJ.deachan.domain.auth.presentation.api;

import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchResult;
import deachanPJ.deachan.domain.auth.application.usecase.AcademySwitchUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.AuthUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.LoginCommand;
import deachanPJ.deachan.domain.auth.application.usecase.LoginResult;
import deachanPJ.deachan.domain.auth.application.usecase.RefreshResult;
import deachanPJ.deachan.domain.auth.domain.exception.AuthErrorCode;
import deachanPJ.deachan.domain.auth.domain.exception.LoginLockedException;
import deachanPJ.deachan.domain.auth.domain.model.LoginEntry;
import deachanPJ.deachan.domain.auth.presentation.api.support.AllowedOriginGuard;
import deachanPJ.deachan.domain.auth.presentation.api.support.AuthCookieFactory;
import deachanPJ.deachan.domain.user.domain.model.SuspendedReason;
import deachanPJ.deachan.global.error.CommonErrorCode;
import deachanPJ.deachan.global.error.ForbiddenException;
import deachanPJ.deachan.global.error.NotFoundException;
import deachanPJ.deachan.global.error.ServiceUnavailableException;
import deachanPJ.deachan.global.error.UnauthorizedException;
import deachanPJ.deachan.global.security.Role;
import deachanPJ.deachan.support.WebMvcTestSupport;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, AcademySwitchController.class})
@Import({AuthCookieFactory.class, AllowedOriginGuard.class})
class AuthApiContractTest extends WebMvcTestSupport {

    private static final String LOGIN = "/api/auth/login";
    private static final String REFRESH = "/api/auth/token/refresh";
    private static final String LOGOUT = "/api/auth/logout";
    private static final String FRONT = "http://localhost:5173";
    private static final String LOGIN_BODY =
            "{\"username\":\"hong123\",\"password\":\"abcd1234\",\"entry\":\"STUDENT\"}";

    @MockitoBean
    AuthUseCase authUseCase;

    @MockitoBean
    AcademySwitchUseCase academySwitchUseCase;

    @Test
    @DisplayName("로그인은 액세스 토큰과 역할만 본문으로, 리프레시 토큰은 쿠키로만 준다")
    void login() throws Exception {
        given(authUseCase.login(new LoginCommand("hong123", "abcd1234", LoginEntry.STUDENT)))
                .willReturn(new LoginResult("access", "refresh", Role.STUDENT));

        // 못 쓰는 토큰이 헤더에 남아 있어도 로그인할 수 있다
        mockMvc.perform(json(LOGIN, LOGIN_BODY).header("Authorization", bearer("broken-token")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(2)))
                .andExpect(jsonPath("$.accessToken").value("access"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(refreshCookie("refresh", Duration.ofDays(14)));
    }

    @Test
    @DisplayName("재발급은 쿠키를 읽어 액세스 토큰만 본문으로, 새 리프레시 토큰은 쿠키로 준다")
    void refresh() throws Exception {
        given(authUseCase.refresh("old")).willReturn(new RefreshResult("access", "new"));

        mockMvc.perform(withCookie(REFRESH).header("Origin", FRONT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(1)))
                .andExpect(jsonPath("$.accessToken").value("access"))
                .andExpect(refreshCookie("new", Duration.ofDays(14)));
    }

    @Test
    @DisplayName("로그아웃은 로그인 토큰이나 쿠키가 없어도 204이고 쿠키를 지운다")
    void logout() throws Exception {
        mockMvc.perform(withCookie(LOGOUT).header("Origin", FRONT))
                .andExpect(status().isNoContent())
                .andExpect(refreshCookie("", Duration.ZERO));
        mockMvc.perform(post(LOGOUT).header("Origin", FRONT))
                .andExpect(status().isNoContent())
                .andExpect(refreshCookie("", Duration.ZERO));

        verify(authUseCase).logout("old");
        verify(authUseCase).logout(null);
    }

    @Test
    @DisplayName("공개 API는 정지 여부를 다시 확인하지 않는다")
    void publicApisSkipStatusCheck() throws Exception {
        mockMvc.perform(withCookie(LOGOUT).header("Origin", FRONT)
                        .header("Authorization", bearer(tokens.academyAdmin(71, 7))))
                .andExpect(status().isNoContent());

        verify(accountStatusRepository, never()).findStatus(any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {REFRESH, LOGOUT})
    @DisplayName("쿠키를 쓰는 API는 허용한 프론트에서 온 요청만 받는다. Origin이 없을 때만 Referer를 본다")
    void originCheck(String path) throws Exception {
        for (MockHttpServletRequestBuilder rejected : List.of(
                withCookie(path),
                withCookie(path).header("Origin", "https://evil.example.com"),
                withCookie(path).header("Origin", "null"),
                // 서버 자신의 주소는 CORS 검사를 지나지만 허용 목록에는 없다
                withCookie(path).header("Origin", "http://localhost"),
                withCookie(path).header("Origin", "https://evil.example.com").header("Referer", FRONT + "/login"),
                withCookie(path).header("Referer", "https://evil.example.com/?next=" + FRONT),
                withCookie(path).header("Referer", FRONT + ".evil.example.com/"),
                withCookie(path).header("Referer", "http://localhost:5173@evil.example.com/"),
                withCookie(path).header("Referer", "not a url"))) {
            mockMvc.perform(rejected)
                    .andExpect(status().isForbidden())
                    .andExpect(header().doesNotExist("Set-Cookie"));
        }
        verifyNoInteractions(authUseCase);

        given(authUseCase.refresh("old")).willReturn(new RefreshResult("access", "new"));
        mockMvc.perform(withCookie(path).header("Referer", FRONT + "/seats?id=1"))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("Origin과 Referer가 모두 없으면 공통 모양의 403 FORBIDDEN이다")
    void missingOriginBody() throws Exception {
        expectFailure(withCookie(REFRESH), 403, "FORBIDDEN");
    }

    @Test
    @DisplayName("로그인 실패는 이유별 상태와 코드로 나가고 쿠키를 주지 않는다")
    void loginFailures() throws Exception {
        given(authUseCase.login(any()))
                .willThrow(new UnauthorizedException(AuthErrorCode.LOGIN_FAILED))
                .willThrow(new LoginLockedException())
                .willThrow(new ForbiddenException(CommonErrorCode.ACCOUNT_SUSPENDED, "이용이 정지된 계정입니다",
                        Map.of("suspendedReason", SuspendedReason.LEAVE)))
                .willThrow(new ServiceUnavailableException(
                        AuthErrorCode.AUTH_UNAVAILABLE, new IllegalStateException("redis:6379")));

        expectFailure(json(LOGIN, LOGIN_BODY), 401, "LOGIN_FAILED")
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 일치하지 않습니다"));
        expectFailure(json(LOGIN, LOGIN_BODY), 423, "LOGIN_LOCKED");
        expectFailure(json(LOGIN, LOGIN_BODY), 403, "ACCOUNT_SUSPENDED")
                .andExpect(jsonPath("$.details.suspendedReason").value("LEAVE"));
        String unavailable = expectFailure(json(LOGIN, LOGIN_BODY), 503, "AUTH_UNAVAILABLE")
                .andReturn().getResponse().getContentAsString();
        assertThat(unavailable).doesNotContain("redis");
    }

    @Test
    @DisplayName("재발급할 수 없는 토큰은 401 INVALID_REFRESH_TOKEN이다")
    void refreshFailure() throws Exception {
        given(authUseCase.refresh(null)).willThrow(new UnauthorizedException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        expectFailure(post(REFRESH).header("Origin", FRONT), 401, "INVALID_REFRESH_TOKEN");
    }

    @Test
    @DisplayName("로그인 입력값이 빠지거나 형식이 틀리면 400이다")
    void loginValidation() throws Exception {
        expectFailure(json(LOGIN, "{}"), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.details.errors.length()").value(3));
        expectFailure(json(LOGIN, LOGIN_BODY.replace("STUDENT", "TEACHER")), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.details.errors[0].field").value("entry"));
        // 줄바꿈으로 가짜 로그 줄을 만드는 시도
        expectFailure(json(LOGIN, LOGIN_BODY.replace("hong123", "hong\\nevent=fake")), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.details.errors[0].field").value("username"));
        verifyNoInteractions(authUseCase);
    }

    @Test
    @DisplayName("학원 전환은 전환하지 않은 슈퍼어드민만 할 수 있다")
    void switchAcademy() throws Exception {
        given(academySwitchUseCase.switchTo(1L, 7L))
                .willReturn(new AcademySwitchResult("switched", 7L, Duration.ofMinutes(30)));

        switchTo(7, tokens.superAdmin(1)).andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(3)))
                .andExpect(jsonPath("$.accessToken").value("switched"))
                .andExpect(jsonPath("$.academyId").value(7))
                .andExpect(jsonPath("$.expiresInSeconds").value(1800))
                .andExpect(header().doesNotExist("Set-Cookie"));
        for (String token : List.of(
                tokens.switchedSuperAdmin(1, 8), tokens.academyAdmin(71, 7), tokens.student(72, 7))) {
            switchTo(7, token).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        mockMvc.perform(post("/api/internal/academies/7/switch")).andExpect(status().isUnauthorized());

        verify(academySwitchUseCase).switchTo(1L, 7L);
    }

    @Test
    @DisplayName("없는 학원으로 전환하면 404 ACADEMY_NOT_FOUND이다")
    void switchToUnknownAcademy() throws Exception {
        given(academySwitchUseCase.switchTo(1L, 99L))
                .willThrow(new NotFoundException(AcademyErrorCode.ACADEMY_NOT_FOUND));

        switchTo(99, tokens.superAdmin(1)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACADEMY_NOT_FOUND"));
    }

    @Test
    @DisplayName("/api/auth 아래라도 공개 목록에 없는 주소는 로그인이 필요하다")
    void otherAuthPathsNeedLogin() throws Exception {
        mockMvc.perform(post("/api/auth/unknown")).andExpect(status().isUnauthorized());
    }

    private ResultActions expectFailure(MockHttpServletRequestBuilder request, int status, String code)
            throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    private ResultActions switchTo(long academyId, String token) throws Exception {
        return mockMvc.perform(post("/api/internal/academies/{id}/switch", academyId).header("Authorization", bearer(token)));
    }

    private MockHttpServletRequestBuilder json(String path, String body) {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletRequestBuilder withCookie(String path) {
        return post(path).cookie(new Cookie("refreshToken", "old"));
    }

    /** 쿠키 속성이 하나라도 바뀌면 프론트 로그인이 깨지므로 통째로 비교한다(Expires는 시각이라 뺀다). */
    private ResultMatcher refreshCookie(String value, Duration maxAge) {
        return result -> assertThat(result.getResponse().getHeaders("Set-Cookie")).singleElement()
                .satisfies(cookie -> assertThat(List.of(cookie.split("; ")))
                        .filteredOn(part -> !part.startsWith("Expires="))
                        .containsExactlyInAnyOrder("refreshToken=" + value, "Path=/api/auth",
                                "Max-Age=" + maxAge.toSeconds(), "HttpOnly", "SameSite=Strict"));
    }
}
