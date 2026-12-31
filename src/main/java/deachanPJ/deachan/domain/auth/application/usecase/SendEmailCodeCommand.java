package deachanPJ.deachan.domain.auth.application.usecase;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.global.security.Role;

/** 로그인하지 않았으면 userId·role·academyId 모두 null */
public record SendEmailCodeCommand(
        EmailCodePurpose purpose, String email, String username, Long userId, Role role, Long academyId) {

    /** 이메일 로그 노출 방지 */
    @Override
    public String toString() {
        return "SendEmailCodeCommand[purpose=" + purpose + "]";
    }
}
