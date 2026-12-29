package deachanPJ.deachan.global.logging;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 서비스 메서드의 걸린 시간과 성공·실패를 메트릭(Timer)으로 남긴다.
 * 예: {@code @Monitored(name = "reservation.processing.duration", domain = "reservation", action = "create")}
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Monitored {

    String name();

    String description() default "";

    String domain();

    String action();
}
