package deachanPJ.deachan.domain.auth.presentation.api;

import deachanPJ.deachan.domain.auth.application.usecase.AccountRecoveryUseCase;
import deachanPJ.deachan.domain.auth.presentation.api.request.FindLoginIdRequest;
import deachanPJ.deachan.domain.auth.presentation.api.request.ResetPasswordRequest;
import deachanPJ.deachan.domain.auth.presentation.api.response.FindLoginIdResponse;
import deachanPJ.deachan.global.security.PermitAllEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "계정 찾기")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AccountRecoveryController {

    private final AccountRecoveryUseCase accountRecoveryUseCase;

    @Operation(summary = "아이디 찾기 (STU-06)")
    @ApiResponse(responseCode = "200", description = "인증번호가 맞고 계정이 있음")
    @ApiResponse(responseCode = "400", description = "INVALID_EMAIL_CODE")
    @ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND")
    @ApiResponse(responseCode = "429", description = "TOO_MANY_ATTEMPTS")
    @ApiResponse(responseCode = "503", description = "AUTH_UNAVAILABLE")
    @PostMapping("/find-login-id")
    @PermitAllEndpoint
    public ResponseEntity<FindLoginIdResponse> findLoginId(@Valid @RequestBody FindLoginIdRequest request) {
        return ResponseEntity.ok(FindLoginIdResponse.from(
                accountRecoveryUseCase.findLoginIds(request.email(), request.code())));
    }

    @Operation(summary = "비밀번호 재설정 (STU-07)")
    @ApiResponse(responseCode = "204", description = "변경 완료. 모든 기기 로그아웃")
    @ApiResponse(responseCode = "400", description = "INVALID_EMAIL_CODE")
    @ApiResponse(responseCode = "404", description = "MEMBER_NOT_FOUND")
    @ApiResponse(responseCode = "429", description = "TOO_MANY_ATTEMPTS")
    @ApiResponse(responseCode = "503", description = "AUTH_UNAVAILABLE")
    @PostMapping("/password-reset")
    @PermitAllEndpoint
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        accountRecoveryUseCase.resetPassword(request.toCommand());
        return ResponseEntity.noContent().build();
    }
}
