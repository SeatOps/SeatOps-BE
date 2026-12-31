package deachanPJ.deachan.domain.auth.presentation.api.response;

public record VerifyEmailCodeResponse(boolean verified, int expiresInSeconds) {
}
