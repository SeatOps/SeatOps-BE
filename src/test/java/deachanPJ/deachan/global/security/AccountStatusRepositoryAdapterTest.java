package deachanPJ.deachan.global.security;

import deachanPJ.deachan.global.security.AccountStatusRepository.AccountStatus;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** 직접 쓴 쿼리라 실제 MySQL로 확인한다. */
class AccountStatusRepositoryAdapterTest extends IntegrationTestSupport {

    @Autowired
    AccountStatusRepository accountStatusRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    TenantFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = new TenantFixture(jdbcTemplate);
        fixture.insertAcademy(7L, "ACTIVE");
        fixture.insertAcademy(8L, "SUSPENDED");
        fixture.insertUser(71L, 7L, "ACADEMY_ADMIN", "ACTIVE");
        fixture.insertUser(72L, 7L, "STUDENT", "SUSPENDED");
        fixture.insertUser(1L, null, "SUPER_ADMIN", "ACTIVE");
    }

    @AfterEach
    void tearDown() {
        fixture.deleteAll();
    }

    @Test
    @DisplayName("사용자와 토큰의 학원 상태를 함께 읽는다")
    void findsStatus() {
        assertThat(accountStatusRepository.findStatus(71L, 7L)).contains(new AccountStatus(false, false));
        assertThat(accountStatusRepository.findStatus(72L, 7L)).contains(new AccountStatus(true, false));
        assertThat(accountStatusRepository.findStatus(1L, 8L)).contains(new AccountStatus(false, true));
        assertThat(accountStatusRepository.findStatus(1L, null)).contains(new AccountStatus(false, false));
        assertThat(accountStatusRepository.findStatus(999L, 7L)).isEmpty();
    }
}
