package deachanPJ.deachan.domain.user.dto.response;

public record VerifyExistingUserResponse(
        Long userId,           // 인증 성공 시 다음 단계(아이디/비번 입력)에서 사용할 PK
        boolean isVerified,    // 인증 성공 여부
        boolean isAlreadySignedUp, // 이미 회원가입을 완료한 기존 회원인지 여부
        String message         // 프론트에서 띄워줄 메시지
) {
    // 인증 성공 (가입 가능)
    public static VerifyExistingUserResponse success(Long userId) {
        return new VerifyExistingUserResponse(userId, true, false, "재원생 인증에 성공했습니다. 아이디와 비밀번호를 설정해주세요.");
    }

    // 이미 가입된 회원
    public static VerifyExistingUserResponse alreadySignedUp() {
        return new VerifyExistingUserResponse(null, false, true, "이미 회원가입이 완료된 정보입니다. 승인 대기 혹은 로그인을 시도해주세요.");
    }

    // 정보 불일치
    public static VerifyExistingUserResponse notFound() {
        return new VerifyExistingUserResponse(null, false, false, "일치하는 재원생 정보가 없습니다. 정보를 다시 확인하거나 학원에 문의해주세요.");
    }
}
