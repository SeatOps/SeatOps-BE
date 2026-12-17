package deachanPJ.deachan.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;

import java.util.List;

import static deachanPJ.deachan.architecture.ArchitectureRules.ENDPOINTS_DECLARE_AUTHORITY;
import static deachanPJ.deachan.architecture.ArchitectureRules.PORTS_TAKE_ACADEMY_ID;
import static deachanPJ.deachan.architecture.ArchitectureRules.WRITE_ENDPOINTS_ARE_AUDITED;
import static org.assertj.core.api.Assertions.assertThat;

class ArchitectureTest {

    private static final String ROOT = "deachanPJ.deachan";

    static final List<ArchRule> RULES =
            List.of(ENDPOINTS_DECLARE_AUTHORITY, WRITE_ENDPOINTS_ARE_AUDITED, PORTS_TAKE_ACADEMY_ID);

    @ParameterizedTest(name = "{0}")
    @FieldSource("RULES")
    @DisplayName("운영 코드가 규칙을 지킨다")
    void productionCode(ArchRule rule) {
        rule.check(new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT));
    }

    @ParameterizedTest(name = "{0}")
    @FieldSource("RULES")
    @DisplayName("따라 할 예시 도메인이 규칙을 지킨다")
    void sampleDomain(ArchRule rule) {
        JavaClasses sample = new ClassFileImporter().importPackages(ROOT + ".sample");

        // 검사할 대상이 없어서 통과한 것이 아님을 함께 확인한다
        rule.allowEmptyShould(false).check(sample);
    }

    @Test
    @DisplayName("@PreAuthorize가 없는 매핑 메서드를 잡는다")
    void detectsMissingPreAuthorize() {
        assertThat(violations(ENDPOINTS_DECLARE_AUTHORITY))
                .singleElement().asString().contains("withoutPreAuthorize");
    }

    @Test
    @DisplayName("@Audited가 없는 쓰기 매핑을 모두 잡고 GET은 넘어간다")
    void detectsMissingAudited() {
        assertThat(violations(WRITE_ENDPOINTS_ARE_AUDITED)).hasSize(5)
                .noneMatch(message -> message.contains("withoutPreAuthorize"));
    }

    @Test
    @DisplayName("academyId를 받지 않는 조회·삭제 포트 메서드를 잡고 예외 표시와 save는 넘어간다")
    void detectsMissingAcademyId() {
        assertThat(violations(PORTS_TAKE_ACADEMY_ID)).hasSize(2)
                .anyMatch(message -> message.contains("findAllWithoutAcademy"))
                .anyMatch(message -> message.contains("deleteById"));
    }

    private List<String> violations(ArchRule rule) {
        return rule.evaluate(new ClassFileImporter().importPackages(ROOT + ".architecture.violation"))
                .getFailureReport().getDetails();
    }
}
