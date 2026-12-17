package deachanPJ.deachan.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import deachanPJ.deachan.global.audit.Audited;
import deachanPJ.deachan.global.security.NotTenantScoped;
import deachanPJ.deachan.global.security.PermitAllEndpoint;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

/** 사람이 빠뜨리기 쉬운 약속을 테스트로 막는다. 아직 컨트롤러가 없어도 통과하도록 빈 대상을 허용한다. */
final class ArchitectureRules {

    private static final Set<RequestMethod> WRITE_METHODS = EnumSet.of(
            RequestMethod.POST, RequestMethod.PUT, RequestMethod.PATCH, RequestMethod.DELETE);

    /** 매핑 애노테이션이 붙은 모든 메서드를 본다. 컨트롤러가 구현하는 인터페이스에 매핑을 적어도 걸린다. */
    static final ArchRule ENDPOINTS_DECLARE_AUTHORITY = methods()
            .that(areEndpoints())
            .should().beAnnotatedWith(PreAuthorize.class)
            .orShould().beAnnotatedWith(PermitAllEndpoint.class)
            .as("컨트롤러 매핑 메서드에는 @PreAuthorize(공개 API면 @PermitAllEndpoint)가 있어야 한다")
            .allowEmptyShould(true);

    static final ArchRule WRITE_ENDPOINTS_ARE_AUDITED = methods()
            .that(areWriteEndpoints())
            .should().beAnnotatedWith(Audited.class)
            .orShould().beAnnotatedWith(PermitAllEndpoint.class)
            .as("POST·PUT·PATCH·DELETE 매핑 메서드에는 @Audited(공개 API면 @PermitAllEndpoint)가 있어야 한다")
            .allowEmptyShould(true);

    /** 조회뿐 아니라 삭제·수정도 본다. save 계열만 빠진다(도메인 객체가 academyId를 들고 있다). */
    static final ArchRule PORTS_TAKE_ACADEMY_ID = methods()
            .that(areTenantScopedPortMethods())
            .should(takeAcademyId())
            .as("리포지토리 포트 메서드는 Long academyId를 받아야 한다(학원에 속하지 않으면 @NotTenantScoped)")
            .allowEmptyShould(true);

    private ArchitectureRules() {
    }

    private static DescribedPredicate<JavaMethod> areEndpoints() {
        return DescribedPredicate.describe("컨트롤러 매핑 메서드", method -> mappingOf(method) != null);
    }

    private static DescribedPredicate<JavaMethod> areWriteEndpoints() {
        return DescribedPredicate.describe("쓰기 매핑 메서드", method -> {
            RequestMapping mapping = mappingOf(method);
            // method를 적지 않은 @RequestMapping은 모든 HTTP 메서드를 받으므로 쓰기로 본다
            return mapping != null && (mapping.method().length == 0
                    || Arrays.stream(mapping.method()).anyMatch(WRITE_METHODS::contains));
        });
    }

    /** @GetMapping·@PostMapping 등은 모두 @RequestMapping으로 합쳐 읽는다. */
    private static RequestMapping mappingOf(JavaMethod method) {
        return AnnotatedElementUtils.findMergedAnnotation(method.reflect(), RequestMapping.class);
    }

    private static DescribedPredicate<JavaMethod> areTenantScopedPortMethods() {
        return DescribedPredicate.describe("리포지토리 포트 메서드", method -> {
            JavaClass owner = method.getOwner();
            return owner.isInterface()
                    && Arrays.asList(owner.getPackageName().split("\\.")).contains("repository")
                    && !method.getModifiers().contains(JavaModifier.STATIC)
                    && !method.getName().startsWith("save")
                    && !owner.isAnnotatedWith(NotTenantScoped.class)
                    && !method.isAnnotatedWith(NotTenantScoped.class);
        });
    }

    private static ArchCondition<JavaMethod> takeAcademyId() {
        return new ArchCondition<>("Long academyId 파라미터를 받는다") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                // 파라미터 이름은 -parameters 옵션으로 클래스 파일에 남는다(Spring Boot 플러그인이 켠다)
                boolean satisfied = Arrays.stream(method.reflect().getParameters())
                        .anyMatch(p -> p.getName().equals("academyId")
                                && (p.getType() == Long.class || p.getType() == long.class));
                events.add(new SimpleConditionEvent(method, satisfied,
                        method.getFullName() + (satisfied ? " 통과" : " 에 academyId 파라미터가 없다")));
            }
        };
    }
}
