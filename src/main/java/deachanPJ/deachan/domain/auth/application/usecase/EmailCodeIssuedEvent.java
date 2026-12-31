package deachanPJ.deachan.domain.auth.application.usecase;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;

/** 메일을 보낼 번호 발급. academyId는 메일의 학원 이름용이며 아이디 찾기는 null */
public record EmailCodeIssuedEvent(EmailCodePurpose purpose, String email, String code, Long academyId) {

    /** 이메일·번호 로그 노출 방지 */
    @Override
    public String toString() {
        return "EmailCodeIssuedEvent[purpose=" + purpose + "]";
    }
}
