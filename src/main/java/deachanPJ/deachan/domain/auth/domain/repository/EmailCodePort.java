package deachanPJ.deachan.domain.auth.domain.repository;

import deachanPJ.deachan.domain.auth.domain.model.EmailCodePurpose;
import deachanPJ.deachan.domain.auth.domain.model.IssueResult;
import deachanPJ.deachan.domain.auth.domain.model.VerifyResult;
import deachanPJ.deachan.global.security.NotTenantScoped;

/** 인증번호 저장소. 저장소를 쓸 수 없으면 ServiceUnavailableException(503) */
@NotTenantScoped(reason = "로그인 전에도 쓰여 학원을 알 수 없음. 이메일 기준으로 저장")
public interface EmailCodePort {

    /** 재발송 간격·하루 횟수 확인과 번호 저장을 한 번에 처리 */
    IssueResult issue(EmailCodePurpose purpose, String email, String code);

    /** 번호 비교. 맞아도 지우지 않음 */
    VerifyResult verify(EmailCodePurpose purpose, String email, String code);
}
