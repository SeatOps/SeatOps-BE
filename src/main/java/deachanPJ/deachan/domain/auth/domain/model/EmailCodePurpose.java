package deachanPJ.deachan.domain.auth.domain.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 인증번호를 쓰는 곳. 이름은 Redis 키와 API 값으로 그대로 사용 */
@Getter
@RequiredArgsConstructor
public enum EmailCodePurpose {

    SIGNUP("회원가입"),
    FIND_LOGIN_ID("아이디 찾기"),
    PASSWORD_RESET("비밀번호 재설정"),
    CHANGE_EMAIL("이메일 변경");

    /** 메일 제목·본문에 넣는 이름 */
    private final String label;
}
