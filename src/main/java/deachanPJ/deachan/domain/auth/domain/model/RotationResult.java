package deachanPJ.deachan.domain.auth.domain.model;

public enum RotationResult {
    ROTATED,
    /** 로그아웃했거나 만료됐거나 끊긴 세션 */
    SESSION_MISSING,
    /** 이미 새것으로 바뀐 토큰이 다시 왔다. 그 사용자의 모든 세션을 끊은 뒤 돌려준다 */
    REUSE_DETECTED
}
