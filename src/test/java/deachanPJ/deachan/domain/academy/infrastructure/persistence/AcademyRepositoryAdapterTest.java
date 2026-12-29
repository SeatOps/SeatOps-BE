package deachanPJ.deachan.domain.academy.infrastructure.persistence;

import deachanPJ.deachan.domain.academy.domain.exception.AcademyErrorCode;
import deachanPJ.deachan.domain.academy.domain.model.Academy;
import deachanPJ.deachan.domain.academy.domain.model.AcademySort;
import deachanPJ.deachan.domain.academy.domain.model.AcademyStatus;
import deachanPJ.deachan.domain.academy.domain.model.AcademySummary;
import deachanPJ.deachan.domain.academy.domain.repository.AcademyRepository;
import deachanPJ.deachan.global.error.ConflictException;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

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

    @Test
    @DisplayName("관리자 수는 정지 계정을 포함하고 학생은 빼며, 없으면 0이다")
    void findSummaries_countsAdmins() {
        insertAcademy(7L, "가", 1);
        insertAcademy(8L, "나", 2);
        TenantFixture fixture = new TenantFixture(jdbcTemplate);
        fixture.insertUser(71L, 7L, "ACADEMY_ADMIN", "ACTIVE");
        fixture.insertUser(72L, 7L, "ACADEMY_ADMIN", "SUSPENDED");
        fixture.insertUser(73L, 7L, "STUDENT", "ACTIVE");

        assertThat(academyRepository.findSummaries(AcademySort.NAME))
                .extracting(AcademySummary::id, AcademySummary::adminCount)
                .containsExactly(tuple(7L, 2L), tuple(8L, 0L));
    }

    @Test
    @DisplayName("LATEST는 등록 시각 내림차순이고 같으면 id가 큰 것이 먼저다")
    void findSummaries_latest() {
        insertAcademy(1L, "다", 2);
        insertAcademy(2L, "가", 1);
        insertAcademy(3L, "나", 2);

        assertThat(academyRepository.findSummaries(AcademySort.LATEST))
                .extracting(AcademySummary::id)
                .containsExactly(3L, 1L, 2L);
    }

    @Test
    @DisplayName("NAME은 이름 오름차순이고 상태와 등록 시각을 함께 읽는다")
    void findSummaries_name() {
        insertAcademy(1L, "다", 1);
        insertAcademy(2L, "가", 2);

        assertThat(academyRepository.findSummaries(AcademySort.NAME))
                .containsExactly(
                        new AcademySummary(2L, "가", AcademyStatus.ACTIVE, 0, LocalDateTime.of(2026, 12, 2, 9, 0)),
                        new AcademySummary(1L, "다", AcademyStatus.ACTIVE, 0, LocalDateTime.of(2026, 12, 1, 9, 0)));
    }

    private void insertAcademy(long id, String name, int day) {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, day, 9, 0);
        jdbcTemplate.update(
                "INSERT INTO academy (academy_id, name, status, created_at, updated_at) VALUES (?, ?, 'ACTIVE', ?, ?)",
                id, name, createdAt, createdAt);
    }
}
