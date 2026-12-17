package deachanPJ.deachan.global.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 쓰기 API(POST·PUT·PATCH·DELETE) 컨트롤러 메서드에 붙인다. 빠뜨리면 ArchUnit 테스트가 실패한다.
 * 슈퍼어드민이 학원 전환 상태로 실행했을 때만 audit_log에 남고, 그 밖의 사용자에게는 아무 일도 하지 않는다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {

    /** 무엇을 했는지. 예: CLASSROOM_CREATE */
    String action();

    /** 무엇에 했는지. 예: CLASSROOM */
    String targetType();

    /** 대상 ID를 꺼내는 SpEL. 경로 변수는 "#classroomId", 새로 만든 것은 응답 본문의 "#result.id". */
    String target();
}
