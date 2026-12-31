package deachanPJ.deachan.domain.auth.domain.model;

/** 인증번호 메일에 담을 값. 아이디 찾기는 academyName이 null */
public record EmailCodeMail(String to, String academyName, EmailCodePurpose purpose, String code) {

    /** 이메일·번호 로그 노출 방지 */
    @Override
    public String toString() {
        return "EmailCodeMail[purpose=" + purpose + "]";
    }
}
