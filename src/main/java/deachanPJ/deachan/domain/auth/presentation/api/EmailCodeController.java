package deachanPJ.deachan.domain.auth.presentation.api;

import deachanPJ.deachan.domain.auth.application.usecase.EmailCodeUseCase;
import deachanPJ.deachan.domain.auth.domain.model.EmailCodePolicy;
import deachanPJ.deachan.domain.auth.presentation.api.request.SendEmailCodeRequest;
import deachanPJ.deachan.domain.auth.presentation.api.request.VerifyEmailCodeRequest;
import deachanPJ.deachan.domain.auth.presentation.api.response.SendEmailCodeResponse;
import deachanPJ.deachan.domain.auth.presentation.api.response.VerifyEmailCodeResponse;
import deachanPJ.deachan.global.security.AuthenticatedUser;
import deachanPJ.deachan.global.security.PermitAllEndpoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "이메일 인증번호")
@RestController
@RequestMapping("/api/auth/email-codes")
@RequiredArgsConstructor
public class EmailCodeController {

    private final EmailCodeUseCase emailCodeUseCase;

    /** 이메일 변경만 로그인이 필요해 로그인 정보를 선택으로 받음 */
    @Operation(summary = "이메일 인증번호 발송 (STU-03, STU-06, STU-07, STU-17)",
            description = "SIGNUP은 아직 지원하지 않아 400")
    @ApiResponse(responseCode = "202", description = "발송 요청 접수")
    @ApiResponse(responseCode = "409", description = "EMAIL_DUPLICATED")
    @ApiResponse(responseCode = "429", description = "TOO_MANY_REQUESTS, DAILY_LIMIT_EXCEEDED")
    @ApiResponse(responseCode = "503", description = "AUTH_UNAVAILABLE")
    @PostMapping
    @PermitAllEndpoint
    public ResponseEntity<SendEmailCodeResponse> send(@Valid @RequestBody SendEmailCodeRequest request) {
        emailCodeUseCase.send(request.toCommand(AuthenticatedUser.find().orElse(null)));
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(new SendEmailCodeResponse((int) EmailCodePolicy.TTL.toSeconds()));
    }

    @Operation(summary = "인증번호 확인 (STU-03, STU-07)")
    @ApiResponse(responseCode = "200", description = "인증번호가 맞음")
    @ApiResponse(responseCode = "400", description = "INVALID_EMAIL_CODE")
    @ApiResponse(responseCode = "429", description = "TOO_MANY_ATTEMPTS")
    @ApiResponse(responseCode = "503", description = "AUTH_UNAVAILABLE")
    @PostMapping("/verify")
    @PermitAllEndpoint
    public ResponseEntity<VerifyEmailCodeResponse> verify(@Valid @RequestBody VerifyEmailCodeRequest request) {
        int remaining = emailCodeUseCase.verify(request.purpose(), request.email(), request.code());
        return ResponseEntity.ok(new VerifyEmailCodeResponse(true, remaining));
    }
}
