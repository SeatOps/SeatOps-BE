package deachanPJ.deachan.domain.user.domain.model;

/** 초대 메일에 담을 값 */
public record InvitationMail(String to, String academyName, String name, String username, String token) {

    /** 이메일·토큰 로그 노출 방지 */
    @Override
    public String toString() {
        return "InvitationMail[username=" + username + "]";
    }
}
