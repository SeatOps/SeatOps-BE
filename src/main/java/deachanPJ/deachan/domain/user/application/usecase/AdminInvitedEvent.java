package deachanPJ.deachan.domain.user.application.usecase;

/** DB에 없는 토큰 원문을 이벤트로 전달 */
public record AdminInvitedEvent(
        Long invitationId, String academyName, String name,
        String username, String email, String token
) {

    @Override
    public String toString() {
        return "AdminInvitedEvent[invitationId=" + invitationId + "]";
    }
}