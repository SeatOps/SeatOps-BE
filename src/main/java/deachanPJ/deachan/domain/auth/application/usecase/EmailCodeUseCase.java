package deachanPJ.deachan.domain.auth.application.usecase;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;

public interface EmailCodeUseCase {

    /** 인증번호 발급. 대상 계정이 있을 때만 메일 발송 */
    void send(SendEmailCodeCommand command);

    /** @return 번호가 유효한 남은 초 */
    int verify(EmailCodePurpose purpose, String email, String code);
}
