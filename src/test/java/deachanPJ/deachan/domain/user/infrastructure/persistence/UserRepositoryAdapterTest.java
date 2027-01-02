package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.repository.UserRepository;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** 직접 작성한 UPDATE는 실제 MySQL로 확인 */
class UserRepositoryAdapterTest extends IntegrationTestSupport {

    @Autowired
    UserRepository repository;
    @Autowired
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        TenantFixture fixture = new TenantFixture(jdbcTemplate);
        fixture.insertAcademy(7L, "ACTIVE");
        fixture.insertUser(72L, 7L, "STUDENT", "ACTIVE");
        jdbcTemplate.update("UPDATE users SET updated_at = '2000-01-01', email_verified_at = '2000-01-02' "
                + "WHERE user_id = 72");
    }

    @AfterEach
    void tearDown() {
        new TenantFixture(jdbcTemplate).deleteAll();
    }

    @Test
    void updatePassword_changesOnlyPasswordAndUpdatedAt() {
        assertThat(repository.updatePassword(7L, 72L, "new-hash")).isTrue();

        Map<String, Object> row = row();
        assertThat(row.get("password")).isEqualTo("new-hash");
        assertThat((LocalDateTime) row.get("updated_at")).isAfter(LocalDateTime.of(2001, 1, 1, 0, 0));
        assertThat((LocalDateTime) row.get("email_verified_at")).isEqualTo(LocalDateTime.of(2000, 1, 2, 0, 0));
    }

    @Test
    void updatePassword_otherAcademy_changesNothing() {
        assertThat(repository.updatePassword(8L, 72L, "new-hash")).isFalse();

        assertThat(row().get("password")).isEqualTo("hash");
    }

    private Map<String, Object> row() {
        return jdbcTemplate.queryForMap(
                "SELECT password, updated_at, email_verified_at FROM users WHERE user_id = 72");
    }
}
