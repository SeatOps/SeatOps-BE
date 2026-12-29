package deachanPJ.deachan.global.security;

/**
 * 리프레시 토큰에 담긴 값. 역할과 학원은 담지 않고 재발급할 때 DB에서 다시 읽는다.
 *
 * @param sessionId 로그인한 기기를 가리키는 sid
 */
public record RefreshTokenClaims(Long userId, String sessionId) {
}
