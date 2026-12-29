package deachanPJ.deachan.domain.auth.application.usecase;

import java.util.List;

/**
 * 이 사용자들의 모든 로그인을 끊어 달라는 요청. 정지·승인 취소·역할 변경·학원 정지를 저장하는 트랜잭션 안에서 발행하면
 * 커밋된 뒤에 처리된다.
 */
public record UserSessionsRevokeRequested(List<Long> userIds) {

    public UserSessionsRevokeRequested {
        userIds = List.copyOf(userIds);
    }
}
