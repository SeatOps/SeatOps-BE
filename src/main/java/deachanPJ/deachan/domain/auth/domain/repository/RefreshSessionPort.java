package deachanPJ.deachan.domain.auth.domain.repository;

import deachanPJ.deachan.domain.auth.domain.model.RefreshSession;
import deachanPJ.deachan.domain.auth.domain.model.RotationResult;
import deachanPJ.deachan.global.security.NotTenantScoped;

import java.util.Collection;

/**
 * 로그인한 기기별 리프레시 토큰 저장소. 저장소를 쓸 수 없으면 통과시키지 않고 ServiceUnavailableException(503)을 던진다.
 */
@NotTenantScoped(reason = "본인 세션만 다루고 사용자 ID로 구분한다")
public interface RefreshSessionPort {

    /** 이 세션의 현재 토큰을 저장한다. 다른 기기의 세션은 그대로 둔다. */
    void replace(RefreshSession session, String refreshToken);

    /** 받은 토큰이 현재 토큰일 때만 새 토큰으로 바꾼다. 비교와 교체는 나눌 수 없는 한 동작이다. */
    RotationResult rotate(RefreshSession session, String presentedToken, String nextToken);

    /**
     * 받은 토큰이 현재 토큰일 때만 이 세션을 끊는다. 이미 회전된 옛 토큰이면 아무것도 하지 않는다
     * (재발급과 로그아웃이 겹친 정상 사용자를 탈취로 보고 모든 기기에서 끊지 않기 위해서다).
     */
    void revoke(RefreshSession session, String presentedToken);

    /** 여러 사용자의 모든 세션을 한 번에 끊는다. */
    void revokeAll(Collection<Long> userIds);
}
