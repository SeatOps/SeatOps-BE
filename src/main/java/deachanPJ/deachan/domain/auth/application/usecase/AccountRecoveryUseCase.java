package deachanPJ.deachan.domain.auth.application.usecase;

import java.util.List;

/** 아이디 찾기·비밀번호 재설정 */
public interface AccountRecoveryUseCase {

    List<FoundAccount> findLoginIds(String email, String code);

    void resetPassword(ResetPasswordCommand command);
}
