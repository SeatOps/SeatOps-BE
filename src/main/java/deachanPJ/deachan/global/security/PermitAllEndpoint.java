package deachanPJ.deachan.global.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 로그인 없이 부르는 공개 API라는 표시. @PreAuthorize·@Audited 검사(ArchUnit)와 쓰기 상태 재확인에서 빠진다.
 * 이 표시만으로 열리지는 않는다. 주소도 SecurityConfig의 공개 목록에 있어야 한다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PermitAllEndpoint {
}
