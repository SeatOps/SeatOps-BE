package deachanPJ.deachan.domain.auth.domain.model;

/**
 * 로그인한 기기 하나.
 *
 * @param sessionId 로그인할 때 만든 임의 값. 재발급해도 바뀌지 않는다
 */
public record RefreshSession(Long userId, String sessionId) {
}
