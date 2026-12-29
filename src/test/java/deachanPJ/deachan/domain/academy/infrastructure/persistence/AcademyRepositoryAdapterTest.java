package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** UNIQUE 제약과 대소문자 규칙(collation)은 실제 MySQL로 확인한다. */
class AcademyRepositoryAdapterTest extends IntegrationTestSupport {

    @Autowired
    AcademyRepository academyRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @AfterEach
    void tearDown() {
        new TenantFixture(jdbcTemplate).deleteAll();
    }

    @Test
    @DisplayName("저장하면 id가 생기고 같은 값으로 조회된다")
    void save_assignsIdAndKeepsStatus() {
        Academy saved = academyRepository.save(academy("시대원 영통"));

        assertThat(saved.id()).isNotNull();
        assertThat(saved.name()).isEqualTo("시대원 영통");
        assertThat(saved.status()).isEqualTo(AcademyStatus.ACTIVE);
        assertThat(academyRepository.findById(saved.id())).contains(saved);
    }

    @Test
    @DisplayName("이름 중복 확인은 대소문자를 구분하지 않는다")
    void existsByName_ignoresCase() {
        academyRepository.save(academy("Abc"));

        assertThat(academyRepository.existsByName("abc")).isTrue();
        assertThat(academyRepository.existsByName("abcd")).isFalse();
    }

    @Test
    @DisplayName("같은 이름을 두 번 저장하면 409 예외다")
    void save_duplicatedName_conflict() {
        academyRepository.save(academy("시대원 영통"));

        assertThatThrownBy(() -> academyRepository.save(academy("시대원 영통")))
                .isInstanceOfSatisfying(ConflictException.class, e ->
                        assertThat(e.getErrorCode()).isEqualTo(AcademyErrorCode.ACADEMY_NAME_DUPLICATED));
    }

    private static Academy academy(String name) {
        return new Academy(null, name, AcademyStatus.ACTIVE);
    }
}
