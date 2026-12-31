package deachanPJ.deachan.domain.auth.presentation.api;

import deachanPJ.deachan.domain.auth.application.usecase.AuthUseCase;
import deachanPJ.deachan.domain.auth.application.usecase.LoginResult;
import deachanPJ.deachan.domain.auth.application.usecase.RefreshResult;
import deachanPJ.deachan.domain.auth.presentation.api.request.LoginRequest;
import deachanPJ.deachan.domain.auth.presentation.api.response.LoginResponse;
import deachanPJ.deachan.domain.auth.presentation.api.response.RefreshResponse;
import deachanPJ.deachan.domain.auth.presentation.api.support.AllowedOriginGuard;
import deachanPJ.deachan.domain.auth.presentation.api.support.AuthCookieFactory;
import deachanPJ.deachan.global.security.PermitAllEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 액세스 토큰은 응답 본문, 리프레시 토큰은 자바스크립트가 읽을 수 없는 쿠키로만 주고받는다. */
@Tag(name = "인증")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthUseCase authUseCase;
    private final AuthCookieFactory cookieFactory;
    private final AllowedOriginGuard originGuard;

    @Operation(summary = "로그인 (STU-05)")
    @ApiResponse(responseCode = "200", description = "로그인됨. 리프레시 토큰은 쿠키")
    @ApiResponse(responseCode = "401", description = "LOGIN_FAILED")
    @ApiResponse(responseCode = "403", description = "ACCOUNT_PENDING, ACCOUNT_SUSPENDED, ACADEMY_SUSPENDED")
    @ApiResponse(responseCode = "423", description = "LOGIN_LOCKED")
    @ApiResponse(responseCode = "503", description = "AUTH_UNAVAILABLE")
    @PostMapping("/login")
    @PermitAllEndpoint
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResult result = authUseCase.login(request.toCommand());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.refreshToken(result.refreshToken()).toString())
                .body(new LoginResponse(result.accessToken(), result.role()));
    }

    @Operation(summary = "토큰 재발급 (COM-01)",
            description = "리프레시 토큰 쿠키로 호출")
    @ApiResponse(responseCode = "200", description = "재발급됨")
    @ApiResponse(responseCode = "401", description = "INVALID_REFRESH_TOKEN")
    @ApiResponse(responseCode = "403", description = "ACCOUNT_PENDING, ACCOUNT_SUSPENDED, ACADEMY_SUSPENDED, 허용하지 않는 Origin")
    @ApiResponse(responseCode = "503", description = "AUTH_UNAVAILABLE")
    @PostMapping("/token/refresh")
    @PermitAllEndpoint
    public ResponseEntity<RefreshResponse> refresh(
            HttpServletRequest request,
            @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN, required = false) String refreshToken) {
        originGuard.verify(request);
        RefreshResult result = authUseCase.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.refreshToken(result.refreshToken()).toString())
                .body(new RefreshResponse(result.accessToken()));
    }

    @Operation(summary = "로그아웃 (STU-18)",
            description = "리프레시 토큰 쿠키로 호출")
    @ApiResponse(responseCode = "204", description = "로그아웃됨")
    @ApiResponse(responseCode = "403", description = "허용하지 않는 Origin")
    @ApiResponse(responseCode = "503", description = "AUTH_UNAVAILABLE")
    @PostMapping("/logout")
    @PermitAllEndpoint
    public ResponseEntity<Void> logout(
            HttpServletRequest request,
            @CookieValue(name = AuthCookieFactory.REFRESH_TOKEN, required = false) String refreshToken) {
        originGuard.verify(request);
        authUseCase.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookieFactory.expired().toString())
                .build();
    }
}
