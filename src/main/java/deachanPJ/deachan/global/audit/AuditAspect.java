package deachanPJ.deachan.global.audit;

import deachanPJ.deachan.global.security.AuthenticatedUser;
import deachanPJ.deachan.global.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.SneakyThrows;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.Ordered;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.Order;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * 학원 전환 상태의 쓰기를 audit_log에 남긴다.
 * 컨트롤러 바깥에서 트랜잭션을 먼저 열어 서비스의 @Transactional이 합류하게 하므로,
 * 업무 변경과 기록이 함께 커밋되거나 함께 취소된다.
 * 순서는 가장 안쪽이다. @PreAuthorize가 거부한 요청은 여기까지 오지 않는다.
 */
@Aspect
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class AuditAspect {

    private final SpringDataAuditLogRepository auditLogRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    public AuditAspect(
            SpringDataAuditLogRepository auditLogRepository,
            PlatformTransactionManager transactionManager,
            Clock clock) {
        this.auditLogRepository = auditLogRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Around("@annotation(audited)")
    public Object record(ProceedingJoinPoint joinPoint, Audited audited) throws Throwable {
        LoginUser user = AuthenticatedUser.find().orElse(null);
        if (user == null || !user.isSwitched()) {
            return joinPoint.proceed();
        }
        return transactionTemplate.execute(status -> {
            Object result = proceed(joinPoint);
            auditLogRepository.save(toLog(joinPoint, audited, user, result));
            return result;
        });
    }

    @SneakyThrows
    private Object proceed(ProceedingJoinPoint joinPoint) {
        return joinPoint.proceed();
    }

    private AuditLogJpaEntity toLog(ProceedingJoinPoint joinPoint, Audited audited, LoginUser user, Object result) {
        HttpServletRequest request =
                ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        return AuditLogJpaEntity.builder()
                .academyId(user.academyId())
                .actorUserId(user.userId())
                .action(audited.action())
                .httpMethod(request.getMethod())
                .apiPath(request.getRequestURI())
                .targetType(audited.targetType())
                .targetId(resolveTargetId(joinPoint, audited, result))
                .createdAt(LocalDateTime.now(clock))
                .build();
    }

    private String resolveTargetId(ProceedingJoinPoint joinPoint, Audited audited, Object result) {
        MethodBasedEvaluationContext context = new MethodBasedEvaluationContext(
                joinPoint.getTarget(), ((MethodSignature) joinPoint.getSignature()).getMethod(),
                joinPoint.getArgs(), parameterNameDiscoverer);
        context.setVariable("result", result instanceof ResponseEntity<?> response ? response.getBody() : result);

        Object targetId = expressionParser.parseExpression(audited.target()).getValue(context);
        if (targetId == null) {
            // 파라미터 이름을 틀리게 적으면 null이 된다. 대상 없는 기록을 남기지 않고 요청을 실패시킨다
            throw new IllegalStateException("@Audited target이 비었습니다: " + audited.action() + " " + audited.target());
        }
        return targetId.toString();
    }
}
