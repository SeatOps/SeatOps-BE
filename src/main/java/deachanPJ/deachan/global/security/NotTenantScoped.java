package deachanPJ.deachan.global.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 학원에 속하지 않는 데이터를 다루는 리포지토리 포트(또는 메서드)라는 표시. 학원 자체, 아이디로 찾는 로그인 등.
 * 붙이면 academyId 파라미터 검사(ArchUnit)에서 빠지므로 이유를 적는다.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface NotTenantScoped {

    /** academyId 없이 조회해도 되는 이유 */
    String reason();
}
