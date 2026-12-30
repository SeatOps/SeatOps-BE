package deachanPJ.deachan.domain.user.infrastructure.persistence;

import deachanPJ.deachan.domain.user.domain.model.AdminInvitation;
import deachanPJ.deachan.domain.user.domain.model.InvitationToken;
import deachanPJ.deachan.domain.user.domain.repository.AdminInvitationRepository;
import deachanPJ.deachan.support.IntegrationTestSupport;
import deachanPJ.deachan.support.TenantFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** 직접 작성한 조회·조건부 UPDATE는 실제 MySQL로 확인 */
class AdminInvitationRepositoryAdapterTest extends IntegrationTestSupport {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 10, 0);

    @Autowired
    AdminInvitationRepository repository;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() {
        new TenantFixture(jdbcTemplate).insertAcademy(7L, "ACTIVE");
    }

    @AfterEach
    void tearDown() {
        new TenantFixture(jdbcTemplate).deleteAll();
    }

    @Test
    void findValid_matchesTokenHashAndUsername_untilExpiry() {
        repository.save(invitation("token"));

        assertThat(repository.findValidByTokenHash(InvitationToken.hash("token"), NOW)).isPresent();
        assertThat(repository.findValidByUsername("YTADMIN", NOW)).hasSize(1);
        assertThat(repository.findValidByTokenHash(InvitationToken.hash("token"), NOW.plusHours(24))).isEmpty();
        assertThat(repository.findValidByUsername("ytadmin", NOW.plusHours(25))).isEmpty();
    }

    @Test
    void markUsed_succeedsOnlyOnce() {
        AdminInvitation saved = repository.save(invitation("token"));

        assertThat(markUsed(saved)).isTrue();
        assertThat(markUsed(saved)).isFalse();
        assertThat(repository.findValidByUsername("ytadmin", NOW)).isEmpty();
    }

    @Test
    void expire_invalidatesOldToken() {
        AdminInvitation saved = repository.save(invitation("token"));

        assertThat(expire(saved, NOW)).isTrue();
        assertThat(repository.findValidByTokenHash(InvitationToken.hash("token"), NOW)).isEmpty();
    }

    @Test
    void markUsed_fails_whenResentAfterRead() {
        AdminInvitation read = repository.save(invitation("token"));
        // 수락이 시각을 잰 직후의 재발송
        assertThat(expire(read, NOW.plusNanos(1_000_000))).isTrue();

        assertThat(markUsed(read)).isFalse();
    }

    @Test
    void expire_fails_whenAcceptedAfterRead() {
        AdminInvitation read = repository.save(invitation("token"));
        assertThat(markUsed(read)).isTrue();

        assertThat(expire(read, NOW)).isFalse();
    }

    @Test
    void expire_fails_whenResentAfterRead() {
        AdminInvitation read = repository.save(invitation("token"));
        assertThat(expire(read, NOW.plusNanos(1_000_000))).isTrue();

        assertThat(expire(read, NOW)).isFalse();
    }

    private boolean expire(AdminInvitation invitation, LocalDateTime now) {
        return inTransaction(() -> repository.expire(7L, invitation.getId(), invitation.getExpiresAt(), now));
    }

    private boolean markUsed(AdminInvitation invitation) {
        return inTransaction(() -> repository.markUsed(7L, invitation.getId(), invitation.getExpiresAt(), NOW));
    }

    private boolean inTransaction(java.util.function.BooleanSupplier work) {
        return Boolean.TRUE.equals(
                new TransactionTemplate(transactionManager).execute(status -> work.getAsBoolean()));
    }

    private static AdminInvitation invitation(String token) {
        return AdminInvitation.issue(
                7L, "김원장", "ytadmin", "admin@example.com", InvitationToken.hash(token), NOW);
    }
}
