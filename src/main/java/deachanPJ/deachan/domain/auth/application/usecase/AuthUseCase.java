package deachanPJ.deachan.domain.auth.application.usecase;

public interface AuthUseCase {

    LoginResult login(LoginCommand command);

    /** @param refreshToken 쿠키가 없으면 null */
    RefreshResult refresh(String refreshToken);

    /** 이 기기의 세션만 끊는다. 이미 끊겼거나 쓸 수 없는 토큰이어도 성공으로 본다. */
    void logout(String refreshToken);
}
